package com.vknxworks.cordctrl.data.discord

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

/** The REST endpoints CordCtrl uses, each with the body and query the web client sends. */

/** Percent-encoding for a path segment (unreserved characters kept). */
fun enc(s: String): String {
    val out = StringBuilder()
    for (b in s.toByteArray(Charsets.UTF_8)) {
        val c = b.toInt() and 0xFF
        if (c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || c in '0'.code..'9'.code || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code) out.append(c.toChar())
        else out.append('%').append("%02X".format(c))
    }
    return out.toString()
}

private inline fun <reified T> parseOrThrow(v: JsonElement): T = runCatching { DJson.decodeFromJsonElement<T>(v) }.getOrElse { throw ApiError.Decode(it.message ?: "decode") }

/** Which messages to fetch. */
sealed interface Around {
    data object Latest : Around
    data class Before(val id: Long) : Around
    data class After(val id: Long) : Around
    data class At(val id: Long) : Around
}

/** A file to send: its name and bytes, and whether it's a spoiler. */
data class Upload(val filename: String, val data: ByteArray, var spoiler: Boolean = false, val description: String? = null) {
    fun name(): String = if (spoiler && !filename.startsWith("SPOILER_")) "SPOILER_$filename" else filename
}

/** What a new message replies to. */
data class ReplyTo(val messageId: Long, val channelId: Long, val guildId: Long?, val mention: Boolean)

/** A message of ours, whole: sent, and when it didn't go ([error]: why) sent again exactly as it was. */
data class Unsent(val text: String, val reply: ReplyTo? = null, val files: List<Upload> = emptyList(), val silent: Boolean = false, val error: Throwable? = null)

data class SearchPage(val total: Long, val messages: List<Message>)

data class ThreadPage(val threads: List<Channel>, val firstMessages: List<Message>, val hasMore: Boolean, val total: Long)

data class Pin(val message: Message, val pinnedAt: String?)

suspend fun Rest.me(): User = parseOrThrow(get("/users/@me"))

suspend fun Rest.messages(channel: Long, at: Around, limit: Int): List<Message> {
    val q = when (at) {
        Around.Latest -> ""
        is Around.Before -> "&before=${at.id}"
        is Around.After -> "&after=${at.id}"
        is Around.At -> "&around=${at.id}"
    }
    return get("/channels/$channel/messages?limit=$limit$q").arr().mapNotNull { Message.parse(it) }
}

/** Uploads files to Discord's storage first (the web client's cloud upload), returning the attachment entries. */
suspend fun Rest.upload(channel: Long, files: List<Upload>): List<JsonElement> {
    if (files.isEmpty()) return emptyList()
    val list = files.mapIndexed { i, f -> jsonOf("filename" to f.name(), "file_size" to f.data.size, "id" to i.toString(), "is_clip" to false) }
    val r = post("/channels/$channel/attachments", jsonOf("files" to list))
    val slots = r["attachments"].arr()
    return files.mapIndexed { i, f ->
        val slot = slots.firstOrNull { it["id"].text() == i.toString() } ?: slots.getOrNull(i) ?: throw ApiError.Decode("no upload address")
        putUpload(slot["upload_url"].str() ?: "", f.data)
        val a = mutableMapOf<String, Any?>("id" to i.toString(), "filename" to f.name(), "uploaded_filename" to (slot["upload_filename"].str() ?: ""))
        f.description?.let { a["description"] = it }
        toJson(a)
    }
}

/** Sends a message (what the web client sends: content, nonce, flags, the reply, uploads). */
suspend fun Rest.send(channel: Long, content: String, reply: ReplyTo?, files: List<Upload>, stickerIds: List<Long>, silent: Boolean, nonce: String): Message? {
    val attachments = upload(channel, files)
    val body = linkedMapOf<String, Any?>(
        "mobile_network_type" to "unknown",
        "content" to content,
        "nonce" to nonce,
        "tts" to false,
        "flags" to if (silent) MessageFlags.SUPPRESS_NOTIFICATIONS else 0L,
    )
    if (reply != null) {
        val mr = linkedMapOf<String, Any?>("channel_id" to reply.channelId.toString(), "message_id" to reply.messageId.toString())
        reply.guildId?.let { mr["guild_id"] = it.toString() }
        body["message_reference"] = mr
        if (!reply.mention) body["allowed_mentions"] = mapOf("parse" to listOf("users", "roles", "everyone"), "replied_user" to false)
    }
    if (attachments.isNotEmpty()) {
        body["attachments"] = JsonArray(attachments)
        body["channel_id"] = channel.toString()
        body["type"] = 0
        body["sticker_ids"] = emptyList<String>()
    }
    if (stickerIds.isNotEmpty()) body["sticker_ids"] = stickerIds.map { it.toString() }
    return Message.parse(post("/channels/$channel/messages", toJson(body)))
}

suspend fun Rest.edit(channel: Long, message: Long, content: String): Message? = Message.parse(patch("/channels/$channel/messages/$message", jsonOf("content" to content)))

suspend fun Rest.deleteMessage(channel: Long, message: Long) {
    delete("/channels/$channel/messages/$message")
}

suspend fun Rest.react(channel: Long, message: Long, emoji: Emoji, add: Boolean) {
    val e = enc(emoji.apiName())
    if (add) put("/channels/$channel/messages/$message/reactions/$e/@me?location=Message%20Reaction%20Picker&type=0")
    else delete("/channels/$channel/messages/$message/reactions/$e/0/@me?location=Message&burst=false")
}

/** Who reacted with [emoji] (the first 100). */
suspend fun Rest.reactions(channel: Long, message: Long, emoji: Emoji): List<User> =
    parseOrThrow(get("/channels/$channel/messages/$message/reactions/${enc(emoji.apiName())}?limit=100&type=0"))

suspend fun Rest.typing(channel: Long) {
    post("/channels/$channel/typing", JsonNull)
}

/** Marks [channel] read up to [message]. */
suspend fun Rest.ack(channel: Long, message: Long, flags: Long?) {
    val body = linkedMapOf<String, Any?>("token" to null, "last_viewed" to Snowflake.daysSinceEpoch())
    if (flags != null) body["flags"] = flags
    post("/channels/$channel/messages/$message/ack", toJson(body))
}

/** Marks it unread from a message on (the message before it is the last read one). */
suspend fun Rest.markUnread(channel: Long, before: Long, mentions: Int) {
    post("/channels/$channel/messages/$before/ack", jsonOf("token" to null, "manual" to true, "mention_count" to mentions, "last_viewed" to Snowflake.daysSinceEpoch()))
}

suspend fun Rest.pins(channel: Long): List<Pin> = try {
    get("/channels/$channel/messages/pins?limit=50")["items"].arr().mapNotNull { i -> Message.parse(i["message"])?.let { Pin(it, i["pinned_at"].str()) } }
} catch (e: ApiError.Http) {
    if (e.status != 404) throw e
    get("/channels/$channel/pins").arr().mapNotNull { Message.parse(it) }.map { Pin(it, null) }
}

suspend fun Rest.setPinned(channel: Long, message: Long, pinned: Boolean) {
    val p = "/channels/$channel/messages/pins/$message"
    if (pinned) put(p) else delete(p)
}

/** Searches a server (or one DM when [guild] is null). Discord may answer 202 while it indexes: an empty page. */
suspend fun Rest.search(guild: Long?, channel: Long?, query: String, offset: Int): SearchPage {
    var q = "?content=${enc(query)}"
    if (offset > 0) q += "&offset=$offset"
    val path = if (guild != null) {
        if (channel != null) q += "&channel_id=$channel"
        "/guilds/$guild/messages/search$q"
    } else "/channels/${channel ?: 0}/messages/search$q"
    val v = get(path)
    // Each hit comes as a list with the hit first.
    val msgs = v["messages"].arr().mapNotNull { group -> Message.parse((group as? JsonArray)?.firstOrNull() ?: group) }
    return SearchPage(v["total_results"].long() ?: 0, msgs)
}

/** Recent messages that mention you (the inbox). */
suspend fun Rest.mentions(before: Long?): List<Message> =
    get("/users/@me/mentions?limit=25&roles=true&everyone=true${before?.let { "&before=$it" } ?: ""}").arr().mapNotNull { Message.parse(it) }

suspend fun Rest.profile(user: Long, guild: Long?): Profile =
    parseOrThrow(get("/users/$user/profile?type=popout&with_mutual_guilds=true&with_mutual_friends=false&with_mutual_friends_count=false${guild?.let { "&guild_id=$it" } ?: ""}"))

/** Opens (or finds) the DM with [user]; the channel's JSON. */
suspend fun Rest.openDm(user: Long): JsonElement = post("/users/@me/channels", jsonOf("recipients" to listOf(user.toString())))

/** Threads (posts) of a channel, newest activity first. */
suspend fun Rest.threads(channel: Long, archived: Boolean, offset: Int): ThreadPage {
    val v = get("/channels/$channel/threads/search?archived=$archived&sort_by=last_message_time&sort_order=desc&limit=25&tag_setting=match_some&offset=$offset")
    return ThreadPage(
        threads = v["threads"]?.let { parseOrThrow<List<Channel>>(it) } ?: emptyList(),
        firstMessages = v["first_messages"].arr().mapNotNull { Message.parse(it) },
        hasMore = v["has_more"].bool() ?: false,
        total = v["total_results"].long() ?: 0,
    )
}

/** A new forum post (a thread with its first message); the thread's JSON. */
suspend fun Rest.newPost(forum: Long, title: String, content: String, tags: List<Long>): JsonElement =
    post("/channels/$forum/threads?use_nested_fields=true", jsonOf("name" to title, "auto_archive_duration" to 4320, "applied_tags" to tags.map { it.toString() }, "message" to mapOf("content" to content)))

suspend fun Rest.channel(id: Long): JsonElement = get("/channels/$id")

/** Changes your notification settings for a server (null: for DMs); the new settings' JSON. */
suspend fun Rest.guildSettings(guild: Long?, body: JsonElement): JsonElement = patch("/users/@me/guilds/${guild?.toString() ?: "@me"}/settings", body)

/** Saves (part of) the preloaded settings protobuf, base64-encoded. */
suspend fun Rest.settingsProto(settingsB64: String) = patch("/users/@me/settings-proto/1", jsonOf("settings" to settingsB64))

/** Signs this session out: Discord revokes the token. */
suspend fun Rest.logout() {
    post("/auth/logout", jsonOf("provider" to null, "voip_provider" to null))
}

/** The slash commands usable here. */
suspend fun Rest.commandIndex(guild: Long?, channel: Long): CommandIndex =
    parseOrThrow(get(if (guild != null) "/guilds/$guild/application-command-index" else "/channels/$channel/application-command-index"))

/** Runs a slash command (type 2) or presses a button / picks in a menu (type 3), as the web client does. */
suspend fun Rest.interact(payload: JsonElement) {
    request("POST", "/interactions", Rest.Body.PayloadJson(payload))
}

suspend fun Rest.vote(channel: Long, message: Long, answers: List<Int>) {
    put("/channels/$channel/polls/$message/answers/@me", jsonOf("answer_ids" to answers.map { it.toString() }))
}

/** QR sign-in: trades the ticket for the encrypted token. */
suspend fun Rest.remoteAuthLogin(ticket: String): String =
    post("/users/@me/remote-auth/login", jsonOf("ticket" to ticket))["encrypted_token"].str() ?: throw ApiError.Decode("no token in the answer")

// ---------- Addresses ----------

/** An avatar, icon or emoji address on the CDN, [size] pixels, as PNG. */
fun cdn(ep: Endpoints, path: String, size: Int) = "${ep.cdn}/$path.png?size=$size"

fun avatarUrl(ep: Endpoints, user: User, size: Int): String {
    val h = user.avatar
    if (h != null) return cdn(ep, "avatars/${user.id}/$h", size)
    // The default avatars: by the new-username rule (id >> 22) % 6, or the old tag % 5.
    val d = user.discriminator?.toLongOrNull()?.takeIf { it != 0L }
    val idx = if (d != null) d % 5 else (user.id ushr 22) % 6
    return "${ep.cdn}/embed/avatars/$idx.png"
}

fun guildIconUrl(ep: Endpoints, guild: Long, hash: String, size: Int) = cdn(ep, "icons/$guild/$hash", size)
fun channelIconUrl(ep: Endpoints, channel: Long, hash: String, size: Int) = cdn(ep, "channel-icons/$channel/$hash", size)
fun emojiUrl(ep: Endpoints, id: Long, size: Int) = "${ep.cdn}/emojis/$id.png?size=$size&quality=lossless"
fun stickerUrl(ep: Endpoints, s: StickerItem) = "${ep.media}/stickers/${s.id}.${if (s.formatType == 4) "gif" else "png"}?size=160"
fun bannerUrl(ep: Endpoints, user: Long, hash: String) = cdn(ep, "banners/$user/$hash", 600)

/** A preview of an image from the media proxy, at most w×h, as PNG or JPEG. */
fun previewUrl(proxyUrl: String, w: Int, h: Int): String {
    val sep = if (proxyUrl.contains('?')) '&' else '?'
    val lower = proxyUrl.lowercase()
    val format = if (lower.contains(".jpg") || lower.contains(".jpeg")) "jpeg" else "png"
    return "$proxyUrl${sep}format=$format&width=$w&height=$h"
}

/** A video's first frame from the media proxy. */
fun videoThumbUrl(proxyUrl: String) = "$proxyUrl${if (proxyUrl.contains('?')) '&' else '?'}format=jpeg"

/** The JSON of an object, for re-applying REST answers to the store. */
fun JsonElement.asObject(): JsonObject? = this as? JsonObject
