package com.vknxworks.cordctrl.data.discord

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** The vectors of CordCtrl for Linux's snowflake, model, props, build, zlib, ratelimit, proto, perms and api tests. */
class CoreTest {
    private fun j(s: String): JsonElement = PlainJson.parseToJsonElement(s)

    @Test
    fun snowflakeTimes() {
        // The example from Discord's docs: 175928847299117063 was made 2016-04-30 11:18:25.796 UTC.
        assertEquals(1462015105796L, Snowflake.timeMs(175928847299117063L))
        assertEquals(1462015105796L, Snowflake.timeMs(Snowflake.fromTimeMs(1462015105796L)))
        assertTrue(Snowflake.nonce().toLong() > 175928847299117063L)
    }

    @Test
    fun idsFromStringsAndNumbers() {
        val c = decode<Channel>(j("""{"id":"12","type":1,"guild_id":null,"recipient_ids":["1",2],"position":3}"""))!!
        assertEquals(12L, c.id)
        assertNull(c.guildId)
        assertEquals(listOf(1L, 2L), c.recipientIds)
        assertEquals(1, c.kind)
        val r = decode<Role>(j("""{"id":"5","permissions":"9223372036854775807"}"""))!!
        assertEquals(Long.MAX_VALUE, r.permissions)
    }

    @Test
    fun times() {
        assertEquals(0L, parseTimeMs("1970-01-01T00:00:00+00:00"))
        assertEquals(1462015105796L, parseTimeMs("2016-04-30T11:18:25.796000+00:00"))
        assertEquals(1462015105796L, parseTimeMs("2016-04-30T13:18:25.796+02:00"))
        assertNull(parseTimeMs("nonsense"))
    }

    @Test
    fun lenientMessage() {
        val m = Message.parse(j("""{"id":"5","channel_id":"6","author":{"id":"7","username":"alex","global_name":null},"content":"hi","type":0,"nonce":123,"unknown_field":[1,2],"pinned":null}"""))!!
        assertEquals("alex", m.author.displayName())
        assertEquals("123", m.nonceStr())
        assertTrue(m.isRegular())
        // Written back and read again, it's the same message.
        val again = Message.parse(DJson.encodeToJsonElement(Message.serializer(), m).jsonObject)!!
        assertEquals(m, again)
        assertEquals("6", DJson.encodeToJsonElement(Message.serializer(), m).jsonObject["channel_id"].str())
    }

    @Test
    fun emojiForms() {
        val e = Emoji(9, "blob", animated = true)
        assertEquals("blob:9", e.apiName())
        assertEquals("<a:blob:9>", e.messageForm())
        assertEquals("👍", Emoji(name = "👍").apiName())
    }

    @Test
    fun webViewIsAndroidChrome() {
        val ua = "Mozilla/5.0 (Linux; Android 15; Pixel 6 Build/AP3A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/140.0.7339.0 Mobile Safari/537.36"
        val c = ClientInfo(ua, "nl", 1234)
        assertEquals("Android Chrome", c.browser)
        assertEquals("140.0.7339.0", c.browserVersion)
        assertEquals("Android", c.os)
        val p = c.properties()
        assertEquals(1234L, p["client_build_number"].long())
        assertEquals(false, p["has_client_mods"].bool())
        val back = PlainJson.parseToJsonElement(String(Base64.getDecoder().decode(c.header())))
        assertEquals(ua, back["browser_user_agent"].str())
        // WebKitGTK (the Linux app) reads as Safari on Linux.
        assertEquals("Safari" to "18.0", ClientInfo.browserOf("Mozilla/5.0 (X11; Linux aarch64) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15"))
    }

    @Test
    fun launchSignatureHasNoModBits() {
        repeat(50) { assertTrue(ClientInfo.hasNoModBits(ClientInfo.launchSignature())) }
    }

    @Test
    fun buildNumbers() {
        assertEquals(412345, BuildNumber.findIn("""x={buildNumber:"412345",version:"1"}"""))
        assertEquals(398765, BuildNumber.findIn("""release:"discord_web-abc",build_number:"398765""""))
        assertEquals(400001, BuildNumber.findIn("""buildNumber:e.x, buildNumber","400001""""))
        assertNull(BuildNumber.findIn("nothing here"))
        val html = """<script src="/assets/a.js" defer></script><script nonce="x" src="/assets/b.js"></script>"""
        assertEquals(listOf("/assets/a.js", "/assets/b.js"), BuildNumber.scriptsIn(html))
    }

    @Test
    fun zlibStreamRoundTripSplitFrames() {
        val def = ZlibDeflater()
        val inf = ZlibStream()
        val big = "x".repeat(300_000)
        for (msg in listOf("{\"op\":10}", big, "{\"t\":\"READY\"}")) {
            val data = def.compress(msg)
            // Split into pieces like a WebSocket might.
            val a = data.copyOfRange(0, data.size / 2)
            val b = data.copyOfRange(data.size / 2, data.size)
            assertNull(inf.push(a))
            assertEquals(msg, inf.push(b))
        }
    }

    @Test
    fun routeKeys() {
        assertEquals("POST/channels/123/messages", Limiter.routeKey("POST", "/channels/123/messages"))
        assertEquals("PATCH/channels/123/messages/:id", Limiter.routeKey("PATCH", "/channels/123/messages/456"))
        assertEquals("PUT/channels/1/messages/:id/reactions/:emoji/@me", Limiter.routeKey("PUT", "/channels/1/messages/2/reactions/%F0%9F%91%8D/@me?location=x"))
        assertEquals("GET/users/:id/profile", Limiter.routeKey("GET", "/users/42/profile"))
        assertEquals("GET/guilds/9/messages/search", Limiter.routeKey("GET", "/guilds/9/messages/search"))
    }

    @Test
    fun bucketRunsDryAndResets() {
        val l = Limiter()
        val r = "POST/channels/1/messages"
        assertEquals(0L, l.acquire(r, 0))
        l.update(r, Limiter.Info(200, "b1", 5, 1, 2.5), 0)
        assertEquals(0L, l.acquire(r, 10))
        assertEquals(2480L, l.acquire(r, 20))
        assertEquals(0L, l.acquire(r, 2500))
    }

    @Test
    fun sharedBucketBetweenRoutes() {
        val l = Limiter()
        val info = Limiter.Info(200, "shared", remaining = 0, resetAfter = 1.0)
        l.update("PATCH/channels/1/messages/:id", info, 0)
        l.update("DELETE/channels/1/messages/:id", info, 0)
        assertTrue(l.acquire("DELETE/channels/1/messages/:id", 100) > 0)
    }

    @Test
    fun tooManyRequests() {
        val l = Limiter()
        val r = "PUT/channels/1/messages/:id/reactions/:emoji/@me"
        assertEquals(300L, l.update(r, Limiter.Info(429, "rx", retryAfter = 0.3), 1000))
        assertEquals(200L, l.acquire(r, 1100))
        // A global limit stops every route.
        assertEquals(2000L, l.update(r, Limiter.Info(429, retryAfter = 2.0, global = true), 2000))
        assertEquals(1500L, l.acquire("GET/users/@me", 2500))
        assertEquals(0L, l.acquire("GET/users/@me", 4000))
    }

    @Test
    fun aCustomStatusIsGoneAtItsEnd() {
        fun with(end: Long) = Proto.Settings(customStatus = Proto.CustomStatus(text = "Out walking", expiresAtMs = end))
        assertEquals("Out walking", with(0).customNow(5_000)?.text)
        assertEquals("Out walking", with(5_001).customNow(5_000)?.text)
        assertEquals(null, with(5_000).customNow(5_000))
        assertEquals(null, Proto.Settings().customNow(5_000))
    }

    @Test
    fun foldersAndStatusRoundTrip() {
        val folders = listOf(Proto.Folder(77, "Games", 0x5865F2, listOf(1, 2)), Proto.Folder(null, null, null, listOf(3)))
        val s = Proto.decodeB64(Proto.encodeSettings(folders, "dnd"))!!
        assertEquals(folders, s.folders)
        assertEquals("dnd", s.status)
        // Changing the status keeps the other status field (show_current_game, field 3).
        val c = Proto.CustomStatus(text = "Out walking", emojiName = "🌲")
        val s2 = Proto.decodeB64(Proto.encodeStatus(s.rawStatus, "idle", c))!!
        assertEquals("idle", s2.status)
        assertEquals("Out walking", s2.customStatus?.text)
        assertTrue(s2.rawStatus.any { it.num == 3 })
        assertTrue(s2.folders.isEmpty())
    }

    @Test
    fun unpackedIdsAndGarbage() {
        val ff = Proto.encode(listOf(Proto.Field(1, 1, 5), Proto.Field(1, 1, 6)))
        val top = Proto.encode(listOf(Proto.Field(14, 2, 0, Proto.encode(listOf(Proto.Field(1, 2, 0, ff))))))
        assertEquals(listOf(5L, 6L), Proto.decode(top)!!.folders[0].guildIds)
        assertNull(Proto.decode(byteArrayOf(0xFF.toByte(), 0xFF.toByte())))
        // Large unsigned values survive the round trip.
        val big = Proto.encode(listOf(Proto.Field(2, 0, -1L)))
        assertArrayEquals(big, Proto.encode(Proto.parse(big)!!))
    }

    private fun role(id: Long, perms: Long) = Role(id = id, permissions = perms)

    @Test
    fun overwritesInOrder() {
        val g = 100L
        val roles = listOf(role(g, Perms.VIEW_CHANNEL or Perms.SEND_MESSAGES), role(1, Perms.ATTACH_FILES), role(2, 0))
        val b = Perms.base(g, 9, 5, listOf(1), roles)
        assertEquals(Perms.VIEW_CHANNEL or Perms.SEND_MESSAGES or Perms.ATTACH_FILES, b)
        val ow = listOf(Overwrite(g, 0, 0, Perms.VIEW_CHANNEL), Overwrite(1, 0, Perms.VIEW_CHANNEL, 0))
        assertTrue(Perms.channel(b, g, 5, listOf(1), ow) and Perms.VIEW_CHANNEL != 0L)
        assertEquals(0L, Perms.channel(b, g, 5, emptyList(), ow))
        val ow2 = listOf(Overwrite(5, 1, 0, Perms.SEND_MESSAGES))
        assertEquals(0L, Perms.channel(b, g, 5, listOf(1), ow2) and Perms.SEND_MESSAGES)
    }

    @Test
    fun ownerAndAdmin() {
        val g = 100L
        val roles = listOf(role(g, 0), role(3, Perms.ADMINISTRATOR))
        assertEquals(Perms.ALL, Perms.base(g, 5, 5, emptyList(), roles))
        assertEquals(Perms.ALL, Perms.base(g, null, 5, listOf(3), roles))
        assertEquals(Perms.ALL, Perms.channel(Perms.ALL, g, 5, listOf(3), listOf(Overwrite(g, 0, 0, Perms.VIEW_CHANNEL))))
        assertEquals(Perms.VIEW_CHANNEL, Perms.timedOut(Perms.VIEW_CHANNEL or Perms.SEND_MESSAGES))
    }

    @Test
    fun urls() {
        val ep = Endpoints()
        val u = User(175928847299117063L, "alex", discriminator = "0")
        assertEquals("https://cdn.discordapp.com/embed/avatars/${(175928847299117063L ushr 22) % 6}.png", avatarUrl(ep, u, 64))
        assertEquals("%F0%9F%91%8D", enc("👍"))
        assertEquals("blob%3A12", enc("blob:12"))
        assertEquals("https://media.discordapp.net/attachments/1/2/a.webp?ex=1&format=png&width=400&height=300", previewUrl("https://media.discordapp.net/attachments/1/2/a.webp?ex=1", 400, 300))
        assertEquals("http://127.0.0.1:9/api/v9", Endpoints.local("http://127.0.0.1:9/").api)
        assertEquals("ws://127.0.0.1:9/gateway", Endpoints.local("http://127.0.0.1:9").gateway)
    }

    @Test
    fun gatewayPayloads() {
        val s = Gateway.subscriptions(9, 11, 2)
        assertEquals("[[0,99],[100,199]]", s["subscriptions"]["9"]["channels"]["11"].toString())
        assertEquals(listOf("9"), Gateway.requestMemberIds(9, listOf(1)).get("guild_id").arr().map { it.str() })
        assertFalse(Gateway.presence("idle", true, 5, null)["activities"].arr().isNotEmpty())
    }

    @Test
    fun emojiShortcodes() {
        val t = EmojiTable.load(java.io.File("src/main/assets/emoji.tsv").inputStream())
        assertTrue(t.all.size > 1500)
        assertEquals("👍", t.byName("+1"))
        assertEquals("hi 👍 :nope: there", t.replaceShortcodes("hi :+1: :nope: there"))
        assertEquals("grinning", t.nameOf("😀"))
        assertEquals("😀", t.search("grinning", 3).first().ch)
    }
}
