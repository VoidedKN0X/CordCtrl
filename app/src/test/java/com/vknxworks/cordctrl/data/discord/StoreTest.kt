package com.vknxworks.cordctrl.data.discord

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The vectors of CordCtrl for Linux's state.rs tests. */
class StoreTest {
    private fun j(s: String): JsonElement = PlainJson.parseToJsonElement(s)

    private fun ready(): JsonElement {
        val proto = Proto.encodeSettings(listOf(Proto.Folder(5, "Fun", null, listOf(100))), "online")
        return j(
            """
            {"v":9,"user":{"id":"1","username":"me"},"session_id":"s1",
             "users":[{"id":"2","username":"alex","global_name":"Alex"},{"id":"3","username":"sam"}],
             "guilds":[{"id":"100","joined_at":"2024-01-01T00:00:00+00:00",
               "properties":{"name":"Test server","owner_id":"2","default_message_notifications":1},
               "roles":[{"id":"100","permissions":"68608"},{"id":"101","name":"mods","color":255,"position":2,"permissions":"8192"}],
               "channels":[
                 {"id":"10","type":4,"name":"Text","position":0},
                 {"id":"11","type":0,"name":"general","parent_id":"10","position":0,"last_message_id":"500"},
                 {"id":"12","type":0,"name":"secret","parent_id":"10","position":1,"permission_overwrites":[{"id":"100","type":0,"allow":"0","deny":"1024"}]},
                 {"id":"13","type":2,"name":"Voice","parent_id":"10","position":2}],
               "threads":[{"id":"14","type":11,"name":"a thread","parent_id":"11"}],
               "emojis":[{"id":"900","name":"blob"}]}],
             "merged_members":[[{"user_id":"1","roles":["101"],"nick":"Me!"}]],
             "private_channels":[{"id":"20","type":1,"recipient_ids":["2"],"last_message_id":"600"}],
             "read_state":{"entries":[{"id":"11","last_message_id":"400","mention_count":1},{"id":"20","last_message_id":"600"}],"partial":false,"version":1},
             "user_guild_settings":{"entries":[{"guild_id":"100","message_notifications":3,"muted":false,"channel_overrides":[]}],"partial":false,"version":1},
             "user_settings_proto":"$proto",
             "relationships":[{"id":"3","type":2,"user_id":"3"}]}
            """,
        )
    }

    private fun store() = Store().also { it.apply("READY", ready()) }

    private fun msg(id: Long, channel: Long, author: Long, content: String, extra: String = "{}"): JsonObject {
        val base = j("""{"id":"$id","channel_id":"$channel","author":{"id":"$author","username":"u$author"},"content":${PlainJson.encodeToString(kotlinx.serialization.json.JsonElement.serializer(), toJson(content))},"type":0,"timestamp":"2024-05-01T00:00:00+00:00","mentions":[],"mention_roles":[]}""").jsonObject
        return JsonObject(base + j(extra).jsonObject)
    }

    private fun m(o: JsonObject) = Message.parse(o)!!

    @Test
    fun readyBuildsEverything() {
        val s = store()
        assertEquals("me", s.me.username)
        assertEquals("Test server", s.guilds[100]!!.name)
        assertEquals("Me!", s.displayName(100, 1))
        assertEquals("Alex", s.displayName(null, 2))
        assertEquals("Alex", s.channelName(20))
        val first = s.guildList()[0]
        assertTrue(first is GuildEntry.Folder && first.name == "Fun")
        // The secret channel is hidden; the voice channel comes after the text one.
        val sec = s.sections(100)
        assertEquals(1, sec.size)
        assertEquals(listOf("general", "Voice"), sec[0].channels.map { it.name })
        assertEquals(1, s.threadsOf(11).size)
        assertTrue(s.unread(11))
        assertFalse(s.unread(20))
        assertEquals(true to 1, s.guildUnread(100))
        assertTrue(s.canSend(11))
        assertTrue(s.can(11, Perms.MANAGE_MESSAGES))
        assertEquals(255L, s.memberColour(100, 1))
    }

    @Test
    fun notificationsFollowSettings() {
        val s = store()
        // Server default is "only mentions": a plain message doesn't notify, a mention does.
        val plain = m(msg(700, 11, 2, "hi", """{"guild_id":"100"}"""))
        assertEquals(Notify.No, s.shouldNotify(plain))
        val mention = m(msg(701, 11, 2, "<@1>", """{"guild_id":"100","mentions":[{"id":"1","username":"me"}]}"""))
        assertEquals(Notify.Mention, s.shouldNotify(mention))
        // A role mention of your role counts; suppressed roles don't.
        val role = m(msg(702, 11, 2, "<@&101>", """{"guild_id":"100","mention_roles":["101"]}"""))
        assertEquals(Notify.Mention, s.shouldNotify(role))
        // A DM notifies; from a blocked user it doesn't.
        val dm = m(msg(703, 20, 2, "psst"))
        assertEquals(Notify.Message, s.shouldNotify(dm))
        val blocked = m(msg(704, 20, 3, "spam"))
        assertEquals(Notify.No, s.shouldNotify(blocked))
        // Server on "all messages" and the channel muted: plain messages stop, mentions don't.
        s.apply("USER_GUILD_SETTINGS_UPDATE", j("""{"guild_id":"100","message_notifications":0,"suppress_roles":true,"channel_overrides":[{"channel_id":"11","muted":true,"message_notifications":3}]}"""))
        assertEquals(Notify.No, s.shouldNotify(plain))
        assertEquals(Notify.Mention, s.shouldNotify(mention))
        assertEquals(Notify.No, s.shouldNotify(role))
        s.apply("USER_GUILD_SETTINGS_UPDATE", j("""{"guild_id":"100","message_notifications":0,"channel_overrides":[]}"""))
        assertEquals(Notify.Message, s.shouldNotify(plain))
        // @silent messages and Do Not Disturb never notify.
        val silent = m(msg(705, 20, 2, "shh", """{"flags":4096}"""))
        assertEquals(Notify.No, s.shouldNotify(silent))
        s.status = "dnd"
        assertEquals(Notify.No, s.shouldNotify(dm))
        // A timed mute that has ended doesn't count.
        assertFalse(muteActive(true, MuteConfig("2001-01-01T00:00:00+00:00", null), Snowflake.nowMs()))
    }

    @Test
    fun messagesReactionsAcks() {
        val s = store()
        s.addMessages(11, listOf(m(msg(500, 11, 2, "hello"))), latest = true, older = false, requested = 50)
        val ch = s.apply("MESSAGE_CREATE", msg(800, 11, 2, "new <@1>", """{"guild_id":"100","mentions":[{"id":"1","username":"me"}]}"""))
        assertTrue(Change.Messages(11, MsgChange.New(800)) in ch)
        assertEquals(2, s.mentionCount(11))
        s.apply("MESSAGE_REACTION_ADD", j("""{"channel_id":"11","message_id":"800","user_id":"1","emoji":{"name":"👍","id":null}}"""))
        s.apply("MESSAGE_REACTION_ADD_MANY", j("""{"channel_id":"11","message_id":"800","reactions":[{"emoji":{"name":"👍"},"users":["2","3"]}]}"""))
        val r = s.message(11, 800)!!.reactions[0]
        assertEquals(3, r.count)
        assertTrue(r.me)
        s.apply("MESSAGE_REACTION_REMOVE", j("""{"channel_id":"11","message_id":"800","user_id":"1","emoji":{"name":"👍"}}"""))
        assertFalse(s.message(11, 800)!!.reactions[0].me)
        // A partial edit keeps the author.
        s.apply("MESSAGE_UPDATE", j("""{"id":"800","channel_id":"11","content":"edited","edited_timestamp":"2024-05-01T00:01:00+00:00"}"""))
        val e = s.message(11, 800)!!
        assertEquals("edited", e.content)
        assertEquals(2L, e.author.id)
        s.apply("MESSAGE_ACK", j("""{"channel_id":"11","message_id":"800","version":2}"""))
        assertFalse(s.unread(11))
        assertEquals(0, s.mentionCount(11))
        s.apply("MESSAGE_DELETE", j("""{"id":"800","channel_id":"11"}"""))
        assertNull(s.message(11, 800))
        // Our own message with the pending nonce replaces the pending copy.
        s.addPending(m(msg(0, 11, 1, "sending", """{"nonce":"777"}""")))
        s.apply("MESSAGE_CREATE", msg(900, 11, 1, "sending", """{"nonce":"777","guild_id":"100"}"""))
        assertEquals(1, s.messages[11]!!.list.count { it.content == "sending" })
        assertFalse(s.unread(11))
    }

    @Test
    fun memberListOps() {
        val s = store()
        s.apply(
            "GUILD_MEMBER_LIST_UPDATE",
            j(
                """{"guild_id":"100","id":"everyone","member_count":3,"online_count":2,"groups":[{"id":"online","count":2}],
                "ops":[{"op":"SYNC","range":[0,99],"items":[
                  {"group":{"id":"online","count":2}},
                  {"member":{"user":{"id":"2","username":"alex"},"roles":[],"presence":{"status":"online","activities":[]}}},
                  {"member":{"user":{"id":"4","username":"kim"},"roles":[],"presence":{"status":"idle","activities":[]}}}]}]}""",
            ),
        )
        s.apply("GUILD_MEMBER_LIST_UPDATE", j("""{"guild_id":"100","id":"everyone","ops":[{"op":"DELETE","index":1},{"op":"INSERT","index":2,"item":{"member":{"user":{"id":"5","username":"lou"},"roles":[]}}}]}"""))
        val items = s.memberList!!.items.filterNotNull()
        assertEquals(listOf(ListItem.Group("online", 2), ListItem.MemberItem(4), ListItem.MemberItem(5)), items)
        assertEquals("idle", s.statusOf(4))
    }

    @Test
    fun passiveUpdatesAndTyping() {
        val s = store()
        s.apply("PASSIVE_UPDATE_V2", j("""{"guild_id":"100","updated_channels":[{"id":"11","last_message_id":"999"}],"updated_voice_states":[{"user_id":"2","channel_id":"13"}],"removed_voice_states":[]}"""))
        assertEquals(999L, s.channels[11]!!.lastMessageId)
        assertEquals(1, s.voiceMembers(13).size)
        s.apply("TYPING_START", j("""{"channel_id":"11","user_id":"2","timestamp":0}"""))
        assertEquals(listOf(2L), s.typingIn(11))
    }

    @Test
    fun dmsMoveUpAndPollVotes() {
        val s = store()
        s.apply("CHANNEL_CREATE", j("""{"id":"21","type":1,"recipients":[{"id":"3","username":"sam"}],"last_message_id":"100"}"""))
        assertEquals(listOf(20L, 21L), s.privateList())
        s.apply("MESSAGE_CREATE", msg(1000, 21, 3, "hi"))
        assertEquals(21L, s.privateList().first())
        s.addMessages(11, listOf(m(msg(501, 11, 2, "", """{"poll":{"question":{"text":"Tea?"},"answers":[{"answer_id":1,"poll_media":{"text":"Yes"}}]}}"""))), true, false, 50)
        s.apply("MESSAGE_POLL_VOTE_ADD", j("""{"channel_id":"11","message_id":"501","user_id":"1","answer_id":1}"""))
        val pc = s.message(11, 501)!!.poll!!.results!!.answerCounts.single()
        assertEquals(1, pc.count)
        assertTrue(pc.meVoted)
    }
}
