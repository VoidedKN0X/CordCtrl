package com.vknxworks.cordctrl.data

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableIntStateOf
import com.vknxworks.cordctrl.data.discord.ConnState
import com.vknxworks.cordctrl.data.discord.Change
import com.vknxworks.cordctrl.data.discord.ClientInfo
import com.vknxworks.cordctrl.data.discord.Gateway
import com.vknxworks.cordctrl.data.discord.GatewayEvent
import com.vknxworks.cordctrl.data.discord.Message
import com.vknxworks.cordctrl.data.discord.Notify
import com.vknxworks.cordctrl.data.discord.Proto
import com.vknxworks.cordctrl.data.discord.Rest
import com.vknxworks.cordctrl.data.discord.Snowflake
import com.vknxworks.cordctrl.data.discord.MsgChange
import com.vknxworks.cordctrl.data.discord.Store
import com.vknxworks.cordctrl.data.discord.Unsent
import com.vknxworks.cordctrl.data.discord.ack
import com.vknxworks.cordctrl.data.discord.idOf
import com.vknxworks.cordctrl.data.discord.jsonOf
import com.vknxworks.cordctrl.data.discord.logout
import com.vknxworks.cordctrl.data.discord.send
import com.vknxworks.cordctrl.data.discord.settingsProto
import com.vknxworks.cordctrl.data.discord.typing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * The signed-in session: the REST client and the Gateway, the state they build (applied on the main thread, so screens
 * read it directly), and what follows from events: screens redraw what changed, notifications come and go, read states
 * are acknowledged when you read, typing is sent while you type (at most every 8 seconds), you show as idle after 10
 * minutes away (as the web client does) and server subscriptions follow the screen you're on. A port of CordCtrl for
 * Linux's client.rs.
 */
class Session(
    private val app: com.vknxworks.cordctrl.AppContainer,
    token: String,
    info: ClientInfo,
    locale: String,
    timezone: String,
) {
    private val main = Handler(Looper.getMainLooper())
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> })
    val rest = Rest(app.endpoints, info, token, locale, timezone, app.http)
    val store = Store()
    val ep get() = rest.ep

    /** Bumped (at most once a frame) whenever the store changed: Compose screens read it to redraw. */
    val rev = mutableIntStateOf(0)

    /** Every change, for screens that follow one channel precisely. */
    val changes = MutableSharedFlow<Change>(extraBufferCapacity = 512)
    val conn = MutableStateFlow<ConnState>(ConnState.Connecting)

    private var gateway: Gateway? = null
    var viewing: Long? = null
        private set
    private val typingSent = HashMap<Long, Long>()
    private var idle = false
    private var hiddenAt: Long? = null
    private var windowActive = true
    private val wantMembers = HashMap<Long, MutableSet<Long>>()
    private val op8At = HashMap<Long, Long>()
    private var bumpPending = false
    private var idleJob: Job? = null
    private var statusEndJob: Job? = null

    /** The Gateway is closed while CordCtrl is in the background without "Run in the background". */
    var paused = false
        private set

    init {
        rest.onUnauthorized = { main.post { tokenGone() } }
        rest.captchaHook = { c -> app.solveCaptcha(c) }
        connect()
        refreshBuildNumber()
    }

    private fun connect() {
        val g = Gateway(app.http, rest.ep.gateway, rest.token, rest.info, rest.ep.web, compress = true, CoroutineScope(scope.coroutineContext + Dispatchers.Default)) { ev ->
            withContext(Dispatchers.Main.immediate) { onEvent(ev) }
        }
        gateway = g
    }

    fun me(): Long = store.me.id
    val ready: Boolean get() = store.ready

    private fun bump() {
        if (bumpPending) return
        bumpPending = true
        main.post {
            bumpPending = false
            rev.intValue++
        }
    }

    fun emit(ch: Change) {
        changes.tryEmit(ch)
        bump()
    }

    private fun onEvent(ev: GatewayEvent) {
        when (ev) {
            is GatewayEvent.State -> {
                conn.value = ev.state
                bump()
                if (ev.state == ConnState.AuthFailed) tokenGone()
            }
            is GatewayEvent.Dispatch -> {
                val msg = if (ev.name == "MESSAGE_CREATE") Message.parse(ev.data) else null
                val list = store.apply(ev.name, ev.data)
                when (ev.name) {
                    "READY" -> {
                        viewing?.let { subscribeFor(it) }
                        idle = false
                    }
                    "MESSAGE_CREATE" -> msg?.let { onMessage(it) }
                    "MESSAGE_ACK" -> ev.data.idOf("channel_id")?.let { app.notifier.withdraw(it) }
                    "CALL_CREATE", "CALL_UPDATE", "CALL_DELETE" -> ev.data.idOf("channel_id")?.let { c ->
                        val ringing = store.calls[c]?.ringing?.contains(store.me.id) == true
                        app.notifier.call(store, c, ringing)
                    }
                }
                for (c in list) changes.tryEmit(c)
                bump()
                if (ev.name == "READY" || ev.name == "USER_SETTINGS_PROTO_UPDATE") watchStatusEnd()
            }
        }
    }

    private fun onMessage(m: Message) {
        if (m.author.id == me()) {
            app.notifier.withdraw(m.channelId)
            return
        }
        val onScreen = viewing == m.channelId && windowActive
        if (onScreen) {
            // You're looking at it: read straight away.
            if (m.channelId !in keptUnread) ack(m.channelId)
            return
        }
        val kind = store.shouldNotify(m)
        if (kind != Notify.No) app.notifier.message(this, m, kind)
    }

    /** The token was refused: sign in again. */
    private fun tokenGone() {
        stop()
        app.onSignedOutByDiscord()
    }

    /** Ends the session here (the token stays). */
    fun stop() {
        gateway?.stop()
        gateway = null
        idleJob?.cancel()
        statusEndJob?.cancel()
        scope.launch {
            delay(1500)
            scope.cancel()
        }
    }

    /** Signs out: Discord revokes the token, then everything about the account goes from here. */
    suspend fun signOut() {
        runCatching { rest.logout() }
        stop()
    }

    /** Learns the web client's current build number at most once a day. */
    private fun refreshBuildNumber() {
        val s = app.settings.settings.value
        val now = System.currentTimeMillis() / 1000
        if (now - s.buildChecked < 86_400) return
        scope.launch {
            val n = app.discoverBuildNumber(rest)
            app.settings.remember { it.copy(buildChecked = now, buildNumber = n ?: it.buildNumber) }
            if (n != null) rest.info.setBuildNumber(n)
        }
    }

    // ------------------------------------------------------------------ gateway commands

    private fun send(op: Int, d: JsonElement) {
        gateway?.send(op, d)
    }

    /** Heartbeat now (the network came back or the phone woke up). */
    fun check() {
        gateway?.check()
    }

    /** Closes the Gateway while CordCtrl is in the background without "Run in the background". */
    fun pause() {
        if (paused) return
        paused = true
        gateway?.stop()
        gateway = null
    }

    fun resume() {
        if (!paused) return
        paused = false
        connect()
    }

    /** Follows a server while one of its channels is on screen (typing, member list), as the web client does. */
    private fun subscribeFor(channel: Long) {
        val c = store.channels[channel] ?: return
        val guild = c.guildId ?: return
        // Threads show their parent's member list.
        val listChannel = if (c.isThread()) c.parentId ?: channel else channel
        send(37, Gateway.subscriptions(guild, listChannel, 1))
    }

    /** More of the member list (pages of 100). */
    fun memberListPages(channel: Long, pages: Int) {
        val guild = store.channels[channel]?.guildId ?: return
        send(37, Gateway.subscriptions(guild, channel, pages))
    }

    /** The channel on screen (null: none). Sets the page Discord sees and follows its server. */
    fun viewChannel(channel: Long?) {
        viewing = channel
        val page = if (channel != null) "/channels/${store.channels[channel]?.guildId?.toString() ?: "@me"}/$channel" else "/channels/@me"
        rest.setPage(page)
        if (channel != null) {
            subscribeFor(channel)
            app.notifier.withdraw(channel)
        }
    }

    /** Channels marked unread by hand: the open chat doesn't mark them read again by itself; opening the chat anew does. */
    val keptUnread: MutableSet<Long> = java.util.Collections.synchronizedSet(HashSet())

    /** Marks a channel read up to its last message. */
    fun ack(channel: Long) {
        keptUnread.remove(channel)
        val last = store.markRead(channel)
        app.notifier.withdraw(channel)
        if (last == null) return
        val flags = store.ackFlags(channel)
        scope.launch { runCatching { rest.ack(channel, last, flags) } }
        emit(Change.Unread(channel))
    }

    /** Every channel of a server read. */
    fun ackGuild(guild: Long) {
        val g = store.guilds[guild] ?: return
        g.channels.filter { store.unread(it) || store.mentionCount(it) > 0 }.forEach { ack(it) }
    }

    /** You're typing in [channel] (sent at most every 8 seconds). */
    fun typing(channel: Long) {
        val now = Snowflake.nowMs()
        if (now - (typingSent[channel] ?: 0) < 8_000) return
        typingSent[channel] = now
        scope.launch { runCatching { rest.typing(channel) } }
    }

    /** Sent a message: the next keystroke may announce typing again. */
    fun typingDone(channel: Long) {
        typingSent.remove(channel)
    }

    /** Asks for members not known yet (authors on screen), batched, at most once per server every 30 seconds. */
    fun wantMember(guild: Long, user: Long) {
        if (store.members.containsKey(guild to user) || (guild to user) in store.askedMembers) return
        store.askedMembers += guild to user
        val set = wantMembers.getOrPut(guild) { mutableSetOf() }
        set += user
        if (set.size == 1) scope.launch {
            delay(400)
            flushMembers(guild)
        }
    }

    private suspend fun flushMembers(guild: Long) {
        while (true) {
            val wait = 30_000 - (Snowflake.nowMs() - (op8At[guild] ?: 0))
            if (wait <= 0) break
            delay(wait + 50)
        }
        val ids = wantMembers.remove(guild)?.take(100) ?: return
        if (ids.isEmpty()) return
        op8At[guild] = Snowflake.nowMs()
        send(8, Gateway.requestMemberIds(guild, ids))
    }

    /** Members whose names start with [query] (mention suggestions), when allowed right now. */
    fun searchMembers(guild: Long, query: String) {
        val now = Snowflake.nowMs()
        if (now - (op8At[guild] ?: 0) < 30_000 || query.isEmpty()) return
        op8At[guild] = now
        send(8, Gateway.requestMembers(guild, query, Snowflake.nonce()))
    }

    /**
     * Sets your status (online, idle, dnd, invisible) and custom status, everywhere (settings) and for this session.
     * Refused: the one from before is back, and [failed] gets why.
     */
    fun setStatus(status: String, custom: Proto.CustomStatus?, failed: (Throwable) -> Unit) {
        val b64 = Proto.encodeStatus(store.settings.rawStatus, status, custom)
        val (was, wasSet, wasCustom) = Triple(store.status, store.settings.status, store.settings.customStatus)
        showStatus(status, status, custom)
        scope.launch {
            runCatching { rest.settingsProto(b64) }.onFailure {
                if (it is CancellationException) throw it   // signed out, or another account, while it was on its way
                // Not taken: the one from before again, unless it was changed once more meanwhile.
                if (store.settings.status == status && store.settings.customStatus == custom) showStatus(was, wasSet, wasCustom)
                failed(it)
            }
        }
    }

    /** The status, the one in the settings and the custom one: here and for this session. */
    private fun showStatus(status: String, set: String?, custom: Proto.CustomStatus?) {
        store.status = status
        store.settings = store.settings.copy(status = set, customStatus = custom)
        idle = false
        send(3, Gateway.presence(status, false, 0, custom?.let { customActivity(it) }))
        emit(Change.Settings)
        watchStatusEnd()
    }

    /** A custom status with an end: goes from the You page and from this session when it ends. */
    private fun watchStatusEnd() {
        statusEndJob?.cancel()
        val end = store.settings.customNow()?.expiresAtMs?.takeIf { it != 0L } ?: return
        statusEndJob = scope.launch {
            // A minute at a time at most: this clock stands still while the phone sleeps.
            while (true) {
                val left = end - Snowflake.nowMs()
                if (left <= 0) break
                delay(left.coerceAtMost(60_000))
            }
            val own = store.settings.status ?: "online"
            val away = idle && own == "online"
            send(3, Gateway.presence(if (away) "idle" else own, away, if (away) Snowflake.nowMs() else 0, null))
            emit(Change.Settings)
        }
    }

    /** CordCtrl was shown or hidden. */
    fun windowState(visible: Boolean) {
        windowActive = visible
        if (visible) {
            hiddenAt = null
            idleJob?.cancel()
            if (idle) {
                idle = false
                presenceNow(false)
            }
            viewing?.let { if (it in keptUnread) app.notifier.withdraw(it) else ack(it) }
            return
        }
        if (hiddenAt == null) {
            hiddenAt = Snowflake.nowMs()
            // Away for 10 minutes: idle, as the web client reports it.
            idleJob = scope.launch {
                delay(600_000)
                if (!idle) {
                    idle = true
                    presenceNow(true)
                }
            }
            // Messages of channels off screen go from memory.
            store.trimMessages(listOfNotNull(viewing))
        }
    }

    private fun presenceNow(isIdle: Boolean) {
        val status = store.settings.status ?: "online"
        if (status != "online") return
        val since = if (isIdle) Snowflake.nowMs() else 0
        send(3, Gateway.presence(if (isIdle) "idle" else "online", isIdle, since, store.settings.customNow()?.let { customActivity(it) }))
    }

    /** Your custom status as the presence activity Discord expects. */
    private fun customActivity(c: Proto.CustomStatus): JsonElement {
        val a = linkedMapOf<String, Any?>("name" to "Custom Status", "type" to 4, "state" to c.text)
        if (c.emojiName.isNotEmpty() || c.emojiId != 0L) a["emoji"] = mapOf("name" to c.emojiName, "id" to (if (c.emojiId != 0L) c.emojiId.toString() else JsonNull), "animated" to false)
        return jsonOf(*a.toList().toTypedArray())
    }

    /** Applies a REST answer as if it came from the Gateway (sent messages, new DMs, notification settings). */
    fun applyLocal(name: String, data: JsonElement) {
        for (c in store.apply(name, data)) changes.tryEmit(c)
        bump()
    }

    /** Sends a message. It shows at once, greyed out until Discord confirms it; one that didn't go is kept whole. */
    fun post(channel: Long, out: Unsent) {
        val nonce = Snowflake.nonce()
        store.addPending(Message(channelId = channel, guildId = store.channels[channel]?.guildId, author = store.me, content = out.text, nonce = JsonPrimitive(nonce), kind = if (out.reply != null) 19 else 0))
        emit(Change.Messages(channel, MsgChange.New(0)))
        scope.launch {
            runCatching { rest.send(channel, out.text, out.reply, out.files, emptyList(), out.silent, nonce) }
                .onSuccess { m -> m?.let { applyLocal("MESSAGE_CREATE", it.toJson()) } }
                .onFailure { if (store.keepUnsent(channel, nonce, out.copy(error = it))) emit(Change.Messages(channel, MsgChange.Many)) }
        }
    }
}
