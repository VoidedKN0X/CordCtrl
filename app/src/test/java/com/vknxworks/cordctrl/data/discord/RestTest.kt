package com.vknxworks.cordctrl.data.discord

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger

/**
 * The REST client against a local stand-in (made-up data only): the web client's headers, waiting out a 429, a CAPTCHA
 * answered and retried once with its headers, a refused token, and interactions sent as multipart payload_json.
 */
class RestTest {
    private lateinit var server: HttpServer
    private lateinit var rest: Rest
    private val calls = AtomicInteger()
    private val seen = mutableListOf<Map<String, String>>()

    private fun reply(x: HttpExchange, status: Int, body: String, headers: Map<String, String> = emptyMap()) {
        headers.forEach { (k, v) -> x.responseHeaders.add(k, v) }
        val b = body.toByteArray()
        x.sendResponseHeaders(status, if (b.isEmpty()) -1 else b.size.toLong())
        if (b.isNotEmpty()) x.responseBody.use { it.write(b) } else x.close()
    }

    private fun remember(x: HttpExchange) = synchronized(seen) { seen += x.requestHeaders.mapValues { it.value.first() }.mapKeys { it.key.lowercase() } + ("body" to String(x.requestBody.readBytes())) }

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v9/users/@me") { x ->
            remember(x)
            if (calls.incrementAndGet() == 1) reply(x, 429, """{"message":"slow","retry_after":0.2,"global":false}""", mapOf("X-RateLimit-Bucket" to "me"))
            else reply(x, 200, """{"id":"42","username":"tester","global_name":"Test"}""", mapOf("X-RateLimit-Bucket" to "me", "X-RateLimit-Remaining" to "4", "X-RateLimit-Reset-After" to "1"))
        }
        server.createContext("/api/v9/channels/7/messages") { x ->
            remember(x)
            if (x.requestHeaders.getFirst("X-Captcha-Key") == null) reply(x, 400, """{"captcha_key":["captcha-required"],"captcha_sitekey":"site","captcha_service":"hcaptcha","captcha_rqtoken":"rq1"}""")
            else reply(x, 200, """{"id":"900","channel_id":"7","author":{"id":"42","username":"tester"},"content":"hi","type":0,"nonce":"55"}""")
        }
        server.createContext("/api/v9/users/@me/mentions") { x ->
            remember(x)
            reply(x, 401, between ?: """{"message":"401: Unauthorized","code":0}""")
        }
        server.createContext("/api/v9/interactions") { x ->
            remember(x)
            reply(x, 204, "")
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        rest = Rest(Endpoints.local(base), ClientInfo(ClientInfo.FALLBACK_UA, "nl", 1234), "token.for-tests-only", "nl", "Europe/Brussels", OkHttpClient())
    }

    /** What answers 401 instead of the server. */
    @Volatile private var between: String? = null

    @After
    fun stop() = server.stop(0)

    @Test
    fun headersAndRateLimit() = runBlocking {
        val t0 = System.currentTimeMillis()
        val me = rest.me()
        assertEquals("tester", me.username)
        assertEquals(2, calls.get())
        assertTrue("waited for retry_after", System.currentTimeMillis() - t0 >= 200)
        val h = seen.last()
        assertEquals("token.for-tests-only", h["authorization"])
        assertEquals(ClientInfo.FALLBACK_UA, h["user-agent"])
        assertEquals("nl", h["x-discord-locale"])
        assertEquals("Europe/Brussels", h["x-discord-timezone"])
        assertEquals(rest.ep.web, h["origin"])
        val props = PlainJson.parseToJsonElement(String(Base64.getDecoder().decode(h["x-super-properties"])))
        assertEquals(1234L, props["client_build_number"].long())
    }

    @Test
    fun captchaSolvedAndRetried() = runBlocking {
        var asked: Captcha? = null
        rest.captchaHook = { c -> asked = c; "solved-token" }
        val m = rest.send(7, "hi", null, emptyList(), emptyList(), false, "55")
        assertEquals(900L, m?.id)
        assertEquals("site", asked?.sitekey)
        val h = seen.last()
        assertEquals("solved-token", h["x-captcha-key"])
        assertEquals("rq1", h["x-captcha-rqtoken"])
        val body = PlainJson.parseToJsonElement(h["body"]!!)
        assertEquals("hi", body["content"].str())
        assertEquals("55", body["nonce"].str())
    }

    @Test
    fun captchaNotSolved() = runBlocking {
        rest.captchaHook = { null }
        try {
            rest.send(7, "hi", null, emptyList(), emptyList(), false, "1")
            fail()
        } catch (e: ApiError.CaptchaNeeded) {
        }
    }

    @Test
    fun refusedToken() = runBlocking {
        var told = false
        rest.onUnauthorized = { told = true }
        try {
            rest.mentions(null)
            fail()
        } catch (e: ApiError.Unauthorized) {
        }
        assertTrue(told)
    }

    @Test
    fun interactionsAsPayloadJson() = runBlocking {
        rest.interact(jsonOf("type" to 2, "nonce" to "1"))
        val h = seen.last()
        assertTrue(h["content-type"]!!.startsWith("multipart/form-data; boundary=----WebKitFormBoundary"))
        assertTrue(h["body"]!!.contains("name=\"payload_json\"\r\n\r\n{\"type\":2,\"nonce\":\"1\"}"))
    }

    /** A proxy's or a hotel's own 401 says nothing about the sign-in, so it stays. */
    @Test
    fun aRefusalOfSomethingInBetweenKeepsTheSignIn() = runBlocking {
        var told = false
        rest.onUnauthorized = { told = true }
        for (body in listOf("<html>Sign in to the network</html>", "", """{"message":"Unauthorized"}""")) {
            between = body
            try {
                rest.mentions(null)
                fail()
            } catch (e: ApiError.Decode) {
            }
        }
        between = """{"message":"Two factor is required for this operation","code":60003}"""
        try {
            rest.mentions(null)
            fail()
        } catch (e: ApiError.Http) {
            assertEquals("Two factor is required for this operation", e.text)
        }
        assertFalse(told)
    }
}
