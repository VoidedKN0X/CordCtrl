package com.vknxworks.cordctrl.data.discord

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/** Where Discord lives. The defaults are Discord's own; a debug build can point all of them at a local stand-in. */
data class Endpoints(
    /** The REST API, with the version. */
    val api: String = "https://discord.com/api/v9",
    /** The Gateway, without query. */
    val gateway: String = "wss://gateway.discord.gg",
    /** Static files (avatars, icons, emoji). */
    val cdn: String = "https://cdn.discordapp.com",
    /** The media proxy (resized attachments, stickers). */
    val media: String = "https://media.discordapp.net",
    /** The QR sign-in Gateway. */
    val remoteAuth: String = "wss://remote-auth-gateway.discord.gg",
    /** The web app (Origin and Referer headers, links). */
    val web: String = "https://discord.com",
) {
    companion object {
        /** Everything at one local address (the test stand-in). */
        fun local(base: String): Endpoints {
            val b = base.trimEnd('/')
            val ws = b.replaceFirst("http://", "ws://")
            return Endpoints("$b/api/v9", "$ws/gateway", "$b/cdn", "$b/media", "$ws/remote-auth", b)
        }
    }
}

/** A CAPTCHA Discord wants solved before it does what was asked. */
data class Captcha(val service: String, val sitekey: String, val rqdata: String?, val rqtoken: String?, val sessionId: String?)

sealed class ApiError(msg: String) : Exception(msg) {
    /** The token isn't valid any more (signed out elsewhere, changed password). */
    class Unauthorized : ApiError("signed out: sign in again")

    /** Discord answered with an error: status, Discord's error code and message. */
    class Http(val status: Int, val code: Long, val text: String) : ApiError(if (text.isEmpty()) "Discord answered $status" else if (code != 0L) "$text ($code)" else text)

    /** A CAPTCHA was needed and wasn't solved. */
    class CaptchaNeeded : ApiError("the CAPTCHA wasn't solved")

    /** Too many retries after rate limits. */
    class RateLimited : ApiError("Discord is rate limiting: try again in a moment")
    open class Network(why: String) : ApiError("couldn't reach Discord ($why)")

    /** A change went out and no answer came: it isn't known whether Discord carried it out. */
    class NoAnswer : Network("no answer")
    class Decode(why: String) : ApiError("Discord sent something unexpected ($why)")
}

/**
 * Requests to Discord's REST API with the web client's headers, waiting for rate limits instead of running into them,
 * and handing CAPTCHA challenges to the app (you solve them in a web view) before retrying once.
 */
class Rest(
    val ep: Endpoints,
    val info: ClientInfo,
    @Volatile var token: String,
    private val locale: String,
    private val timezone: String,
    base: OkHttpClient,
) {
    /** Cookies in memory only, like the web client's for this session. */
    private val jar = object : CookieJar {
        private val store = HashMap<String, MutableList<Cookie>>()
        @Synchronized
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val l = store.getOrPut(url.host) { mutableListOf() }
            for (c in cookies) {
                l.removeAll { it.name == c.name }
                l += c
            }
        }
        @Synchronized
        override fun loadForRequest(url: HttpUrl): List<Cookie> = store[url.host]?.filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) } ?: emptyList()
    }

    // Requests with your token never follow a "go to this other address" answer: the token stays with Discord's API.
    val client: OkHttpClient = base.newBuilder().cookieJar(jar).followRedirects(false).followSslRedirects(false).connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val limiter = Limiter()

    /** You solve the CAPTCHA (a web view); the answer, or null when closed. */
    @Volatile
    var captchaHook: (suspend (Captcha) -> String?)? = null

    /** Called when Discord says the token is no longer valid. */
    @Volatile
    var onUnauthorized: (() -> Unit)? = null

    /** The page being looked at (Referer), like the web app's address bar. */
    @Volatile
    private var referer = "${ep.web}/channels/@me"

    fun setPage(path: String) {
        referer = "${ep.web}$path"
    }

    private fun headers(b: Request.Builder, auth: Boolean): Request.Builder {
        val lang = if (locale.startsWith("en")) "en-US,en;q=0.9" else "$locale,en-US;q=0.9,en;q=0.8"
        b.header("User-Agent", info.userAgent)
            .header("Accept", "*/*")
            .header("Accept-Language", lang)
            .header("Origin", ep.web)
            .header("Referer", referer)
            .header("X-Super-Properties", info.header())
            .header("X-Discord-Locale", locale)
            .header("X-Discord-Timezone", timezone)
            .header("X-Debug-Options", "bugReporterEnabled")
        if (auth && token.isNotEmpty()) b.header("Authorization", token)
        return b
    }

    sealed interface Body {
        data object None : Body
        data class Json(val v: JsonElement) : Body

        /** multipart/form-data with one `payload_json` part (how the web client sends interactions). */
        data class PayloadJson(val v: JsonElement) : Body
    }

    suspend fun get(path: String) = request("GET", path, Body.None)
    suspend fun post(path: String, body: JsonElement) = request("POST", path, Body.Json(body))
    suspend fun patch(path: String, body: JsonElement) = request("PATCH", path, Body.Json(body))
    suspend fun put(path: String, body: JsonElement? = null) = request("PUT", path, if (body != null) Body.Json(body) else Body.None)
    suspend fun delete(path: String) = request("DELETE", path, Body.None)

    /** One API request: waits for its rate-limit bucket, retries after a 429 (up to 3 times) and once after a CAPTCHA. */
    suspend fun request(method: String, path: String, body: Body): JsonElement {
        val route = Limiter.routeKey(method, path)
        val url = ep.api + path
        var solved: Pair<String, Captcha>? = null
        var tries429 = 0
        while (true) {
            while (true) {
                val wait = limiter.acquire(route, Snowflake.nowMs())
                if (wait == 0L) break
                delay(minOf(wait, 60_000))
            }
            val rb: RequestBody? = when (body) {
                Body.None -> if (method == "GET" || method == "DELETE") null else ByteArray(0).toRequestBody(null)
                is Body.Json -> body.v.toString().toRequestBody(JSON)
                is Body.PayloadJson -> {
                    val boundary = "----WebKitFormBoundary" + ClientInfo.uuid().replace("-", "").take(16)
                    "--$boundary\r\nContent-Disposition: form-data; name=\"payload_json\"\r\n\r\n${body.v}\r\n--$boundary--\r\n"
                        .toRequestBody("multipart/form-data; boundary=$boundary".toMediaType())
                }
            }
            // What only asks for something may go again by itself; a change goes out once.
            val once = if (method == "GET") null else Once(rb ?: ByteArray(0).toRequestBody(null))
            val b = headers(Request.Builder().url(url), true).method(method, once ?: rb)
            solved?.let { (key, c) ->
                b.header("X-Captcha-Key", key)
                c.rqtoken?.let { b.header("X-Captcha-Rqtoken", it) }
                c.sessionId?.let { b.header("X-Captcha-Session-Id", it) }
            }
            val (status, json, info) = withContext(Dispatchers.IO) {
                try {
                    (if (once != null) client.forChanges() else client).newCall(b.build()).execute().use { resp ->
                        val h = { k: String -> resp.header(k) }
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        val json: JsonElement = if (bytes.isEmpty()) JsonNull else runCatching { PlainJson.parseToJsonElement(String(bytes)) }.getOrDefault(JsonNull)
                        // A page from something in between (a proxy's sign-in) isn't the server's answer, also with "200 OK".
                        if (once != null && resp.isSuccessful && String(bytes).trimStart().startsWith("<")) throw ApiError.Decode("a web page")
                        var info = Limiter.Info(
                            status = resp.code,
                            bucket = h("x-ratelimit-bucket"),
                            limit = h("x-ratelimit-limit")?.toIntOrNull(),
                            remaining = h("x-ratelimit-remaining")?.toIntOrNull(),
                            resetAfter = h("x-ratelimit-reset-after")?.toDoubleOrNull(),
                            retryAfter = h("retry-after")?.toDoubleOrNull(),
                            global = h("x-ratelimit-global") == "true",
                        )
                        if (resp.code == 429) {
                            json["retry_after"].double()?.let { info = info.copy(retryAfter = it) }
                            if (json["global"].bool() == true) info = info.copy(global = true)
                        }
                        Triple(resp.code, json, info)
                    }
                } catch (e: IOException) {
                    throw if (once?.sent == true && mayBeDone(path)) ApiError.NoAnswer() else ApiError.Network(short(e))
                }
            }
            val wait = limiter.update(route, info, Snowflake.nowMs())
            if (status == 429) {
                tries429++
                if (tries429 > 3) throw ApiError.RateLimited()
                delay(minOf(wait ?: 1000, 60_000))
                continue
            }
            if (status in 200..299) return json
            if (status == 401) {
                // Only Discord's own no ends the sign-in: a proxy, a VPN or a hotel's Wi-Fi in between can answer 401 too, and
                // Discord itself does for other reasons (60003: it wants a two-factor code for this).
                val no = json["code"].long()
                val said = json["message"].str()
                if (no == null || said == null) throw ApiError.Decode("a 401 that isn't Discord's")
                if (no != 0L && no != 40001L) throw ApiError.Http(status, no, said)
                onUnauthorized?.invoke()
                throw ApiError.Unauthorized()
            }
            if (status == 400 && json["captcha_key"] != null) {
                if (solved != null) throw ApiError.CaptchaNeeded()
                val c = Captcha(
                    service = json["captcha_service"].str() ?: "hcaptcha",
                    sitekey = json["captcha_sitekey"].str() ?: "",
                    rqdata = json["captcha_rqdata"].str(),
                    rqtoken = json["captcha_rqtoken"].str(),
                    sessionId = json["captcha_session_id"].str(),
                )
                val answer = captchaHook?.invoke(c) ?: throw ApiError.CaptchaNeeded()
                solved = answer to c
                continue
            }
            throw ApiError.Http(status, json["code"].long() ?: 0, json["message"].str() ?: "")
        }
    }

    /** Downloads a file (CDN, media proxy, attachments) with the browser's user agent, no token. */
    suspend fun fetch(url: String): ByteArray = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", info.userAgent).header("Accept", "image/webp,image/png,image/*;q=0.8,*/*;q=0.5").build()
        try {
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw ApiError.Http(r.code, 0, "")
                r.body?.bytes() ?: ByteArray(0)
            }
        } catch (e: IOException) {
            throw ApiError.Network(short(e))
        }
    }

    /** Uploads [data] to a cloud upload address (no Discord headers: it's the storage bucket). */
    suspend fun putUpload(url: String, data: ByteArray) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", info.userAgent).header("Origin", ep.web)
            .put(data.toRequestBody("application/octet-stream".toMediaType())).build()
        try {
            client.newBuilder().writeTimeout(600, TimeUnit.SECONDS).build().newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw ApiError.Http(r.code, 0, "upload failed")
            }
        } catch (e: IOException) {
            throw ApiError.Network(short(e))
        }
    }

    companion object {
        private val JSON = "application/json".toMediaType()

        /** Whether an unanswered change may have been carried out: not a sign-in, nor the address for an upload. */
        internal fun mayBeDone(path: String) = !path.startsWith("/auth/") && !path.contains("/remote-auth/") && !path.endsWith("/attachments")

        /** A network error without addresses (they'd be long and carry signatures). */
        fun short(e: IOException): String = when (e) {
            is SocketTimeoutException -> "timed out"
            is java.net.ConnectException, is java.net.UnknownHostException -> "no connection"
            else -> (e.message ?: e.javaClass.simpleName).substringBefore(" for url")
        }
    }
}
