package com.vknxworks.cordctrl.data.discord

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import kotlin.random.Random

/** Where the Gateway connection is. */
sealed interface ConnState {
    data object Connecting : ConnState
    data object Connected : ConnState

    /** Waiting this many seconds before trying again. */
    data class Waiting(val secs: Long) : ConnState

    /** The token was refused (4004): sign in again. */
    data object AuthFailed : ConnState
    data object Stopped : ConnState
}

sealed interface GatewayEvent {
    data class Dispatch(val name: String, val data: JsonElement) : GatewayEvent
    data class State(val state: ConnState) : GatewayEvent
}

/**
 * The Gateway connection: one WebSocket with zlib-stream compression, heartbeats at Discord's interval (the only
 * regular wake-up), identify with the web client's capabilities and properties, resume after drops, and Discord's
 * close codes honoured (a bad token stops it).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Gateway(
    private val http: OkHttpClient,
    private val url: String,
    private val token: String,
    private val info: ClientInfo,
    /** https://discord.com (the Origin header, like a browser's WebSocket). */
    private val origin: String,
    private val compress: Boolean,
    scope: CoroutineScope,
    private val onEvent: suspend (GatewayEvent) -> Unit,
) {
    private sealed interface Cmd {
        data class Send(val v: JsonElement) : Cmd
        data object Check : Cmd
        data object Stop : Cmd
    }

    private sealed interface In {
        data class Text(val t: String) : In
        data class Bin(val b: ByteArray) : In
        data class Closed(val code: Int) : In
    }

    private enum class Outcome { Resume, Identify, AuthFailed, Stop }

    private class Session(val id: String, val resumeUrl: String, var seq: Long?)

    private val cmds = Channel<Cmd>(Channel.UNLIMITED)
    private var session: Session? = null
    private var backoff = 1L
    private val job: Job = scope.launch { run() }

    /** Sends a Gateway command ([op] with data [d]). */
    fun send(op: Int, d: JsonElement) {
        cmds.trySend(Cmd.Send(jsonOf("op" to op, "d" to d)))
    }

    /** Heartbeat now and reconnect unless Discord answers within a few seconds (network changed, phone woke up). */
    fun check() {
        cmds.trySend(Cmd.Check)
    }

    /** Closes the session (Discord shows you offline here at once). */
    fun stop() {
        cmds.trySend(Cmd.Stop)
    }

    val isRunning: Boolean get() = job.isActive

    private suspend fun run() {
        while (true) {
            onEvent(GatewayEvent.State(ConnState.Connecting))
            val base = session?.resumeUrl?.takeIf { it.isNotEmpty() } ?: url
            val full = "${base.trimEnd('/')}/?encoding=json&v=$API_VERSION${if (compress) "&compress=zlib-stream" else ""}"
            val outcome = connection(full)
            when (outcome) {
                Outcome.Stop -> {
                    onEvent(GatewayEvent.State(ConnState.Stopped))
                    return
                }
                Outcome.AuthFailed -> {
                    onEvent(GatewayEvent.State(ConnState.AuthFailed))
                    return
                }
                Outcome.Identify -> session = null
                Outcome.Resume -> {}
            }
            // Wait before the next try (doubling up to a minute, with jitter), unless told to stop.
            val wait = backoff + Random.nextLong(maxOf(backoff, 2))
            backoff = minOf(backoff * 2, 60)
            onEvent(GatewayEvent.State(ConnState.Waiting(wait)))
            val until = System.currentTimeMillis() + wait * 1000
            var go = false
            while (!go) {
                val left = until - System.currentTimeMillis()
                if (left <= 0) break
                val c = select<Cmd?> {
                    cmds.onReceive { it }
                    onTimeout(left) { null }
                }
                when (c) {
                    null -> go = true
                    Cmd.Stop -> {
                        onEvent(GatewayEvent.State(ConnState.Stopped))
                        return
                    }
                    // The network came back: try at once.
                    Cmd.Check -> go = true
                    is Cmd.Send -> {}
                }
            }
        }
    }

    private suspend fun connection(full: String): Outcome {
        val incoming = Channel<In>(Channel.UNLIMITED)
        val req = runCatching {
            Request.Builder().url(full).header("User-Agent", info.userAgent).header("Origin", origin).build()
        }.getOrNull() ?: return Outcome.Resume
        val ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                incoming.trySend(In.Text(text))
            }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                incoming.trySend(In.Bin(bytes.toByteArray()))
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                incoming.trySend(In.Closed(code))
                webSocket.close(1000, null)
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                incoming.trySend(In.Closed(1006))
            }
        })
        val inflater = ZlibStream()
        var interval = 0L
        var nextBeat = Long.MAX_VALUE
        var acked = true
        var checkDeadline = Long.MAX_VALUE
        val sent = ArrayDeque<Long>()
        val connectBy = System.currentTimeMillis() + 20_000
        var hello = false
        fun close(code: Int) {
            ws.close(code, null)
        }
        fun beat() = ws.send(jsonOf("op" to 1, "d" to session?.seq).toString())
        try {
            while (true) {
                val now = System.currentTimeMillis()
                val deadline = minOf(nextBeat, checkDeadline, if (hello) Long.MAX_VALUE else connectBy)
                val ev = select<Any?> {
                    incoming.onReceive { it }
                    cmds.onReceive { it }
                    if (deadline != Long.MAX_VALUE) onTimeout(maxOf(0, deadline - now)) { null }
                }
                when (ev) {
                    null -> {
                        val t = System.currentTimeMillis()
                        if (!hello && t >= connectBy) {
                            ws.cancel()
                            return Outcome.Resume
                        }
                        if (t >= checkDeadline) {
                            close(4000)
                            return Outcome.Resume
                        }
                        if (t >= nextBeat) {
                            if (!acked) {
                                // No answer to the last heartbeat: a dead ("zombied") connection.
                                close(4000)
                                return Outcome.Resume
                            }
                            acked = false
                            if (!beat()) return Outcome.Resume
                            nextBeat = t + interval
                        }
                    }
                    is In.Closed -> {
                        return when (ev.code) {
                            4004 -> Outcome.AuthFailed
                            in 4010..4014 -> Outcome.Stop
                            4007, 4009 -> Outcome.Identify
                            else -> Outcome.Resume
                        }
                    }
                    is In -> {
                        val text = when (ev) {
                            is In.Bin -> try {
                                inflater.push(ev.b) ?: continue
                            } catch (_: Exception) {
                                ws.cancel()
                                return Outcome.Resume
                            }
                            is In.Text -> ev.t
                            else -> continue
                        }
                        val p = runCatching { PlainJson.parseToJsonElement(text) }.getOrNull() ?: continue
                        when (p["op"].long()) {
                            10L -> {
                                hello = true
                                interval = maxOf(p["d"]["heartbeat_interval"].long() ?: 41_250, 1000)
                                // The first heartbeat after a random part of the interval, then every interval.
                                nextBeat = System.currentTimeMillis() + Random.nextLong(interval)
                                acked = true
                                val s = session
                                val first = if (s != null) jsonOf("op" to 6, "d" to mapOf("token" to token, "session_id" to s.id, "seq" to s.seq)) else identify()
                                if (!ws.send(first.toString())) return Outcome.Resume
                            }
                            11L -> {
                                acked = true
                                checkDeadline = Long.MAX_VALUE
                            }
                            1L -> if (!beat()) return Outcome.Resume
                            7L -> {
                                close(4000)
                                return Outcome.Resume
                            }
                            9L -> {
                                val resumable = p["d"].bool() ?: false
                                delay(1000 + Random.nextLong(4000))
                                close(4000)
                                return if (resumable) Outcome.Resume else Outcome.Identify
                            }
                            0L -> {
                                val name = p["t"].str() ?: ""
                                val seq = p["s"].long()
                                val data = p["d"] ?: JsonNull
                                if (name == "READY") session = Session(data["session_id"].str() ?: "", data["resume_gateway_url"].str() ?: "", seq)
                                if (seq != null) session?.seq = seq
                                if (name == "READY" || name == "RESUMED") {
                                    backoff = 1
                                    onEvent(GatewayEvent.State(ConnState.Connected))
                                }
                                onEvent(GatewayEvent.Dispatch(name, data))
                            }
                        }
                    }
                    Cmd.Stop -> {
                        close(1000)
                        return Outcome.Stop
                    }
                    Cmd.Check -> if (interval > 0) {
                        if (!beat()) return Outcome.Resume
                        checkDeadline = System.currentTimeMillis() + 6000
                    }
                    is Cmd.Send -> {
                        val t = System.currentTimeMillis()
                        while (sent.isNotEmpty() && t - sent.first() > 60_000) sent.removeFirst()
                        // Over the budget (120 a minute is Discord's limit): drop it rather than be disconnected.
                        if (sent.size >= 100) continue
                        sent.addLast(t)
                        if (!ws.send(ev.v.toString())) return Outcome.Resume
                    }
                }
            }
        } finally {
            inflater.close()
        }
    }

    private fun identify(): JsonObject = jsonOf(
        "op" to 2,
        "d" to linkedMapOf(
            "token" to token,
            "capabilities" to CAPABILITIES,
            "properties" to info.properties(),
            "presence" to mapOf("status" to "unknown", "since" to 0, "activities" to emptyList<Any>(), "afk" to false),
            "compress" to false,
            "client_state" to mapOf("guild_versions" to emptyMap<String, Any>()),
        ),
    )

    companion object {
        /**
         * The web client's Gateway capabilities (the documented ones it enables): lazy notes, versioned read states
         * and guild settings, deduplicated users, the prioritized READY payload, multiple experiment populations,
         * non-channel read states, auth token refresh, settings as protobuf, client state v2, auto call connect,
         * debounced reactions and passive guild updates v2.
         */
        const val CAPABILITIES = 30717
        const val API_VERSION = 9

        /** Op 37: what to follow in which servers (typing, activities, threads, a channel's member list). */
        fun subscriptions(guild: Long, channel: Long?, pages: Int): JsonObject {
            val sub = linkedMapOf<String, Any?>("typing" to true, "activities" to true, "threads" to true)
            if (channel != null) sub["channels"] = mapOf(channel.toString() to (0 until maxOf(pages, 1)).map { p -> listOf(p * 100, p * 100 + 99) })
            return jsonOf("subscriptions" to mapOf(guild.toString() to sub))
        }

        /** Op 8: members whose name starts with [query] (mention suggestions), with presences. */
        fun requestMembers(guild: Long, query: String, nonce: String) =
            jsonOf("guild_id" to listOf(guild.toString()), "query" to query, "limit" to 10, "presences" to true, "nonce" to nonce)

        /** Op 8: these members (authors of shown messages that aren't known yet). */
        fun requestMemberIds(guild: Long, ids: List<Long>) =
            jsonOf("guild_id" to listOf(guild.toString()), "user_ids" to ids.map { it.toString() }, "presences" to false)

        /** Op 3: your status. */
        fun presence(status: String, afk: Boolean, since: Long, custom: JsonElement?) =
            jsonOf("status" to status, "since" to since, "activities" to listOfNotNull(custom), "afk" to afk)
    }
}
