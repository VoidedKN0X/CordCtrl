package com.vknxworks.cordctrl.data.discord

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import java.security.SecureRandom
import java.util.Base64

/**
 * The client properties ("super properties") the web client sends with the Gateway identify and, base64-encoded, as
 * X-Super-Properties on every request. CordCtrl signs in through Discord's web page in Android's WebView, so it
 * describes itself exactly as that page would: the WebView's own user agent, its version, the system language and
 * the web client's current build number.
 */
class ClientInfo(userAgent: String, val systemLocale: String, build: Int) {
    val userAgent: String = userAgent.ifEmpty { FALLBACK_UA }
    val browser: String
    val browserVersion: String
    val os: String = osOf(this.userAgent)

    @Volatile
    private var build: Int = build
    private val launchId = uuid()
    private val launchSignature = launchSignature()
    private var heartbeat = uuid() to Snowflake.nowMs()

    init {
        val (b, v) = browserOf(this.userAgent)
        browser = b
        browserVersion = v
    }

    fun buildNumber() = build

    fun setBuildNumber(n: Int) {
        if (n > 0) build = n
    }

    /** The analytics heartbeat session, renewed every 30 minutes like the web client's. */
    @Synchronized
    private fun heartbeatSession(): String {
        val now = Snowflake.nowMs()
        if (now - heartbeat.second > 30 * 60 * 1000) heartbeat = uuid() to now
        return heartbeat.first
    }

    /** The properties object, in the web client's field order. */
    fun properties(): JsonObject = JsonObject(
        linkedMapOf(
            "os" to toJson(os),
            "browser" to toJson(browser),
            "device" to toJson(""),
            "system_locale" to toJson(systemLocale),
            "has_client_mods" to toJson(false),
            "browser_user_agent" to toJson(userAgent),
            "browser_version" to toJson(browserVersion),
            "os_version" to toJson(""),
            "referrer" to toJson(""),
            "referring_domain" to toJson(""),
            "referrer_current" to toJson(""),
            "referring_domain_current" to toJson(""),
            "release_channel" to toJson("stable"),
            "client_build_number" to toJson(build),
            "client_event_source" to JsonNull,
            "client_launch_id" to toJson(launchId),
            "launch_signature" to toJson(launchSignature),
            "client_heartbeat_session_id" to toJson(heartbeatSession()),
            "client_app_state" to toJson("focused"),
        ),
    )

    /** The X-Super-Properties header value. */
    fun header(): String = Base64.getEncoder().encodeToString(properties().toString().toByteArray())

    companion object {
        /** Android WebView's user agent, when the WebView can't tell us its own. */
        const val FALLBACK_UA = "Mozilla/5.0 (Linux; Android 15; K) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/140.0.0.0 Mobile Safari/537.36"

        /** A recent web client build, used until the current one is known. */
        const val FALLBACK_BUILD = 470_000

        private val rng = SecureRandom()

        /** The client-mod detection bits of a launch signature (all zero: no mods). */
        private const val MOD_BITS = "00000000100000000001000000010000000010000001000000001000000000000010000010000001000000000100000000000001000000000000100000000000"
        private val MOD_HI = java.lang.Long.parseUnsignedLong(MOD_BITS.substring(0, 64), 2)
        private val MOD_LO = java.lang.Long.parseUnsignedLong(MOD_BITS.substring(64), 2)

        private fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        private fun dashed(h: String) = "${h.substring(0, 8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20, 32)}"

        private fun v4(): ByteArray {
            val b = ByteArray(16)
            rng.nextBytes(b)
            b[6] = ((b[6].toInt() and 0x0F) or 0x40).toByte()
            b[8] = ((b[8].toInt() and 0x3F) or 0x80).toByte()
            return b
        }

        /** A random UUID (version 4). */
        fun uuid(): String = dashed(hex(v4()))

        /** A launch signature as the web client makes one: a random UUID with the client-mod bits all zero. */
        fun launchSignature(): String {
            val b = v4()
            var hi = 0L
            var lo = 0L
            for (k in 0 until 8) hi = (hi shl 8) or (b[k].toLong() and 0xFF)
            for (k in 8 until 16) lo = (lo shl 8) or (b[k].toLong() and 0xFF)
            hi = hi and MOD_HI.inv()
            lo = lo and MOD_LO.inv()
            return dashed("%016x%016x".format(hi, lo))
        }

        /** True when [sig] (a launch signature) has no client-mod bits set. */
        fun hasNoModBits(sig: String): Boolean {
            val h = sig.replace("-", "")
            val hi = java.lang.Long.parseUnsignedLong(h.substring(0, 16), 16)
            val lo = java.lang.Long.parseUnsignedLong(h.substring(16), 16)
            return hi and MOD_HI == 0L && lo and MOD_LO == 0L
        }

        /** The browser and its version as the web client reads them from the user agent. */
        fun browserOf(ua: String): Pair<String, String> {
            fun after(key: String): String? {
                val i = ua.indexOf(key)
                if (i < 0) return null
                return ua.substring(i + key.length).takeWhile { it != ' ' && it != ';' && it != ')' }
            }
            after("Firefox/")?.let { return "Firefox" to it }
            after("Edg/")?.let { return "Edge" to it }
            // Android WebView reports itself like Chrome on Android ("Android Chrome" in Discord's terms).
            after("Chrome/")?.let { return (if (ua.contains("Android")) "Android Chrome" else "Chrome") to it }
            if (ua.contains("Safari/")) return "Safari" to (after("Version/") ?: "")
            return "Unknown" to ""
        }

        private fun osOf(ua: String): String = when {
            ua.contains("Android") -> "Android"
            ua.contains("Windows") -> "Windows"
            ua.contains("Mac OS X") -> "Mac OS X"
            else -> "Linux"
        }
    }
}
