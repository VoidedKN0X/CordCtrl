package com.vknxworks.cordctrl.data.discord

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.spec.MGF1ParameterSpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

/**
 * QR sign-in, as on Discord's own login page: the remote auth Gateway hands out a fingerprint for a QR code; scanning
 * it with the Discord app on another phone (signed in) and confirming there sends back a ticket, traded for this
 * device's token. Everything in between is encrypted to a fresh RSA-OAEP key that only lives in memory.
 */
object RemoteAuth {
    sealed interface Step {
        /** Show this as a QR code. */
        data class Qr(val url: String) : Step

        /** Scanned: who is signing in (ID, username, avatar hash). */
        data class Scanned(val id: String, val username: String, val avatar: String?) : Step

        /** Confirmed on the phone: the token. */
        data class Token(val token: String) : Step

        /** Cancelled on the phone. */
        data object Cancelled : Step

        /** Timed out or failed; show a new code to try again. */
        data class Failed(val why: String) : Step
    }

    private class Fail(msg: String) : Exception(msg)

    fun b64url(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** RSA-OAEP with SHA-256 for both the digest and MGF1 (Discord's choice; Android's default MGF1 is SHA-1). */
    fun decrypt(key: PrivateKey, b64: String): ByteArray {
        val c = Cipher.getInstance("RSA/ECB/OAEPPadding")
        c.init(Cipher.DECRYPT_MODE, key, OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT))
        return c.doFinal(Base64.getDecoder().decode(b64))
    }

    fun fingerprint(spki: ByteArray): String = b64url(MessageDigest.getInstance("SHA-256").digest(spki))

    /** Starts a QR sign-in; steps come out until a token, cancel or failure. Cancelling [scope] ends it. */
    fun start(rest: Rest, scope: CoroutineScope): ReceiveChannel<Step> {
        val out = Channel<Step>(Channel.UNLIMITED)
        scope.launch {
            try {
                run(rest, out)
            } catch (e: Exception) {
                out.trySend(Step.Failed(e.message ?: e.javaClass.simpleName))
            } finally {
                out.close()
            }
        }
        return out
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun run(rest: Rest, out: Channel<Step>) {
        // A 2048-bit key takes a moment on a phone: made off the main thread.
        val pair: KeyPair = withContext(Dispatchers.Default) { KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair() }
        val spki = pair.public.encoded
        val fp = fingerprint(spki)
        val incoming = Channel<String?>(Channel.UNLIMITED)
        var closeCode = 0
        val req = Request.Builder().url("${rest.ep.remoteAuth.trimEnd('/')}/?v=2").header("Origin", rest.ep.web).header("User-Agent", rest.info.userAgent).build()
        val ws = rest.client.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                incoming.trySend(text)
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                closeCode = code
                incoming.trySend(null)
                webSocket.close(1000, null)
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                closeCode = 1006
                incoming.trySend(null)
            }
        })
        var beatEvery = 0L
        var nextBeat = Long.MAX_VALUE
        val connectBy = System.currentTimeMillis() + 20_000
        try {
            while (true) {
                val now = System.currentTimeMillis()
                val deadline = if (beatEvery == 0L) connectBy else nextBeat
                val text = select<String?> {
                    incoming.onReceive { it ?: throw Fail(if (closeCode == 4003) "the code expired" else "the connection closed") }
                    onTimeout(maxOf(0, deadline - now)) { "" }
                }
                if (text == "") {
                    if (beatEvery == 0L) throw Fail("timed out")
                    if (out.isClosedForSend) return
                    ws.send(jsonOf("op" to "heartbeat").toString())
                    nextBeat = System.currentTimeMillis() + beatEvery
                    continue
                }
                val p = PlainJson.parseToJsonElement(text ?: continue)
                when (p["op"].str()) {
                    "hello" -> {
                        beatEvery = maxOf(p["heartbeat_interval"].long() ?: 41_250, 1000)
                        nextBeat = System.currentTimeMillis() + beatEvery
                        ws.send(jsonOf("op" to "init", "encoded_public_key" to Base64.getEncoder().encodeToString(spki)).toString())
                    }
                    "nonce_proof" -> {
                        val nonce = decrypt(pair.private, p["encrypted_nonce"].str() ?: "")
                        ws.send(jsonOf("op" to "nonce_proof", "nonce" to b64url(nonce)).toString())
                    }
                    "pending_remote_init" -> {
                        val got = p["fingerprint"].str() ?: ""
                        if (got != fp) throw Fail("the server's fingerprint doesn't match this device's key")
                        out.send(Step.Qr("${rest.ep.web}/ra/$got"))
                    }
                    "pending_ticket" -> {
                        val payload = String(decrypt(pair.private, p["encrypted_user_payload"].str() ?: ""), Charsets.UTF_8)
                        val parts = payload.split(":", limit = 4)
                        if (parts.size == 4) out.send(Step.Scanned(parts[0], parts[3], parts[2].takeIf { it != "0" && it.isNotEmpty() }))
                    }
                    "pending_login" -> {
                        val enc = rest.remoteAuthLogin(p["ticket"].str() ?: "")
                        out.send(Step.Token(String(decrypt(pair.private, enc), Charsets.UTF_8)))
                        return
                    }
                    "cancel" -> {
                        out.send(Step.Cancelled)
                        return
                    }
                }
            }
        } finally {
            ws.close(1000, null)
        }
    }
}
