package com.vknxworks.cordctrl.ui.chat

import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import com.vknxworks.cordctrl.data.discord.ApiError
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vknxworks.cordctrl.R
import com.vknxworks.cordctrl.container
import com.vknxworks.cordctrl.data.Session
import com.vknxworks.cordctrl.data.discord.Change
import com.vknxworks.cordctrl.data.discord.Emoji
import com.vknxworks.cordctrl.data.discord.Message
import com.vknxworks.cordctrl.data.discord.Perms
import com.vknxworks.cordctrl.data.discord.ReadState
import com.vknxworks.cordctrl.data.discord.User
import com.vknxworks.cordctrl.data.discord.deleteMessage
import com.vknxworks.cordctrl.data.discord.markUnread
import com.vknxworks.cordctrl.data.discord.reactions
import com.vknxworks.cordctrl.data.discord.setPinned
import com.vknxworks.cordctrl.data.discord.stickerUrl
import com.vknxworks.cordctrl.ui.RemoteImage
import com.vknxworks.cordctrl.ui.UserAvatar
import com.vknxworks.cordctrl.ui.components.ConfirmDialog
import com.vknxworks.cordctrl.ui.components.CtrlBottomSheet
import com.vknxworks.cordctrl.ui.components.CtrlTextField
import com.vknxworks.cordctrl.ui.components.ListRow
import com.vknxworks.cordctrl.ui.components.LoadingView
import com.vknxworks.cordctrl.ui.components.MenuSheet
import com.vknxworks.cordctrl.ui.components.SectionLabel
import com.vknxworks.cordctrl.ui.components.SheetAction
import com.vknxworks.cordctrl.ui.copyText
import com.vknxworks.cordctrl.ui.humanize
import com.vknxworks.cordctrl.ui.lock.AppLock
import com.vknxworks.cordctrl.ui.nav.ChatRoute
import com.vknxworks.cordctrl.ui.nav.LocalNavigator
import com.vknxworks.cordctrl.ui.nav.ProfileRoute
import com.vknxworks.cordctrl.ui.theme.CtrlColors
import com.vknxworks.cordctrl.ui.theme.PulseColors
import com.vknxworks.cordctrl.ui.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val QUICK = listOf("👍", "❤️", "😂", "😮", "😢", "🎉")

/** A file to save where you choose (downloaded first). */
@Composable
fun rememberSaveFile(s: Session?): (String, String) -> Unit {
    val ctx = LocalContext.current
    // Kept with the page: Android may end the app behind its file page.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val url = pending
        pending = null
        if (uri == null) return@rememberLauncherForActivityResult
        val app = ctx.applicationContext
        ctx.container.appScope.launch {
            // What was to be saved isn't known any more, or nobody is signed in.
            val signedIn = s != null || kotlinx.coroutines.withTimeoutOrNull(15_000) { ctx.container.session.first { it != null } } != null
            if (url == null || !signedIn) {
                withContext(Dispatchers.IO) { com.vknxworks.cordctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
                withContext(Dispatchers.Main) { app.toast(R.string.backup_save_failed) }
                return@launch
            }
            val ok = runCatching {
                val f = runCatching { ctx.container.images.download(url, uri.lastPathSegment ?: "file") }.getOrElse {
                    withContext(Dispatchers.IO) { com.vknxworks.cordctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
                    throw it
                }
                withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri, "wt")?.use { out -> f.inputStream().use { it.copyTo(out) } } ?: error("no stream") }
            }
            withContext(Dispatchers.Main) { if (ok.isSuccess) app.toast(R.string.saved) else app.toast(ok.exceptionOrNull().let { if (it is ApiError) app.humanize(it) else app.getString(R.string.backup_save_failed) }) }
        }
    }
    return { url, name ->
        pending = url
        AppLock.expectReturn()
        launcher.launch(name)
    }
}

/** What you can do with a message (a long press). */
@Composable
fun MessageActions(s: Session, m: Message, state: ComposerState?, saveFile: (String, String) -> Unit, onPickReaction: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNavigator.current
    val st = s.store
    val channel = m.channelId
    val ch = st.channels[channel]
    val guild = ch?.guildId
    val private = ch?.isPrivate() == true
    val p = st.perms(channel)
    val canManage = p and Perms.MANAGE_MESSAGES != 0L && !private
    val canPin = private || p and (Perms.PIN_MESSAGES or Perms.MANAGE_MESSAGES) != 0L
    val canReact = private || p and Perms.ADD_REACTIONS != 0L || m.reactions.isNotEmpty()
    val me = s.me()
    var confirmDelete by remember { mutableStateOf(false) }
    val link = "${s.ep.web}/channels/${guild?.toString() ?: "@me"}/$channel/${m.id}"
    fun err(e: Throwable) = ctx.toast(ctx.humanize(e))
    if (confirmDelete) {
        ConfirmDialog(stringResource(R.string.delete_message_q), stringResource(R.string.cant_undo), stringResource(R.string.delete), { confirmDelete = false; onDismiss() }) {
            confirmDelete = false
            onDismiss()
            s.scope.launch { runCatching { s.rest.deleteMessage(channel, m.id) }.onFailure { err(it) } }
        }
        return
    }
    MenuSheet(stringResource(R.string.message), onDismiss) {
        if (canReact) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                for (e in QUICK) {
                    val em = Emoji(name = e)
                    val mine = m.reactions.any { it.me && it.emoji.same(em) }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (mine) CtrlColors.Accent.copy(alpha = 0.3f) else PulseColors.Tile)
                            .clickable { onDismiss(); toggleReaction(s, ctx, channel, m.id, em, !mine) },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 22.sp) }
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(PulseColors.Tile).clickable { onDismiss(); onPickReaction() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.AddReaction, stringResource(R.string.add_reaction), tint = CtrlColors.Text)
                }
            }
        }
        if (st.canSend(channel) && m.isRegular() && state != null) SheetAction(stringResource(R.string.reply), Icons.AutoMirrored.Outlined.Reply, onClick = { onDismiss(); state.replyTo(m) })
        if (m.author.id == me && m.isRegular() && m.interactionMetadata == null && m.poll == null && state != null) SheetAction(stringResource(R.string.edit), Icons.Outlined.Edit, onClick = { onDismiss(); state.edit(m) })
        if (m.content.isNotEmpty()) SheetAction(stringResource(R.string.copy_text), Icons.Outlined.ContentCopy, onClick = { onDismiss(); copyText(ctx, m.content) })
        SheetAction(stringResource(R.string.copy_message_link), Icons.Outlined.Link, onClick = { onDismiss(); copyText(ctx, link) })
        if (canPin) SheetAction(stringResource(if (m.pinned) R.string.unpin else R.string.pin), Icons.Outlined.PushPin, onClick = {
            onDismiss()
            s.scope.launch { runCatching { s.rest.setPinned(channel, m.id, !m.pinned) }.onSuccess { ctx.toast(if (m.pinned) R.string.unpinned else R.string.pinned) }.onFailure { err(it) } }
        })
        SheetAction(stringResource(R.string.mark_unread), Icons.Outlined.MarkChatUnread, onClick = {
            onDismiss()
            // The message before this one becomes the last one read.
            val before = m.id - 1
            val read = st.readStates.getOrPut(channel) { ReadState(id = channel) }
            val was = read.lastMessageId
            read.lastMessageId = before
            s.keptUnread += channel
            s.emit(Change.Unread(channel))
            s.scope.launch {
                runCatching { s.rest.markUnread(channel, before, 0) }.onFailure {
                    if (it is CancellationException) throw it   // signed out, or another account, while it was on its way
                    s.keptUnread -= channel
                    // Not taken: as it was, unless the channel was read on meanwhile.
                    if (st.readStates[channel]?.lastMessageId == before) {
                        st.readStates[channel]?.lastMessageId = was
                        s.emit(Change.Unread(channel))
                    }
                    ctx.toast(ctx.humanize(it))
                }
            }
        })
        m.thread?.let { th -> SheetAction(stringResource(R.string.open_thread), Icons.Outlined.AccountTree, onClick = { onDismiss(); nav.navigate(ChatRoute(th.id)) }) }
        m.attachments.firstOrNull()?.let { a -> SheetAction(stringResource(R.string.save_attachment), Icons.Outlined.Download, onClick = { onDismiss(); saveFile(a.url, a.filename) }) }
        if (m.webhookId == null) SheetAction(stringResource(R.string.profile), Icons.Outlined.Person, onClick = { onDismiss(); nav.navigate(ProfileRoute(m.author.id, guild ?: 0)) })
        if (m.author.id == me || canManage) SheetAction(stringResource(R.string.delete), Icons.Outlined.Delete, CtrlColors.Error, onClick = { confirmDelete = true })
    }
}

/** A message that didn't go: retry or delete. */
@Composable
fun PendingMenu(s: Session, m: Message, onSent: () -> Unit, onDismiss: () -> Unit) {
    val nonce = m.nonceStr() ?: return
    val unsure = remember(nonce) { s.store.unsent[nonce]?.error is ApiError.NoAnswer }
    MenuSheet(stringResource(if (unsure) R.string.maybe_sent_title else R.string.not_sent_title), onDismiss) {
        SheetAction(stringResource(R.string.try_again), Icons.Outlined.Refresh, onClick = {
            onDismiss()
            // As it was, with its reply and files; what is being written now stays where it is.
            s.store.unsent[nonce]?.let { out ->
                s.store.removePending(m.channelId, nonce)
                s.post(m.channelId, out.copy(error = null))
                onSent()
            }
        })
        SheetAction(stringResource(R.string.delete), Icons.Outlined.Delete, CtrlColors.Error, onClick = {
            onDismiss()
            s.store.removePending(m.channelId, nonce)
            s.emit(Change.Messages(m.channelId, com.vknxworks.cordctrl.data.discord.MsgChange.Many))
        })
    }
}

/** Who reacted with [emoji]. */
@Composable
fun WhoReacted(s: Session, m: Message, emoji: Emoji, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNavigator.current
    var users by remember { mutableStateOf<List<User>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(m.id, emoji) {
        runCatching { s.rest.reactions(m.channelId, m.id, emoji) }.onSuccess { users = it }.onFailure { error = ctx.humanize(it) }
    }
    val guild = s.store.channels[m.channelId]?.guildId
    val title = emoji.name.orEmpty().let { if (emoji.id != null) ":$it:" else it }
    MenuSheet(title, onDismiss) {
        when {
            error != null -> Text(error!!, color = CtrlColors.Error, modifier = Modifier.padding(16.dp))
            users == null -> LoadingView()
            else -> users!!.forEachIndexed { i, u ->
                ListRow(s.store.displayName(guild, u.id), subtitle = u.username, leading = { UserAvatar(u, 32.dp) }, divider = i > 0, onClick = { onDismiss(); nav.navigate(ProfileRoute(u.id, guild ?: 0)) })
            }
        }
    }
}

sealed interface Picked {
    data class E(val emoji: Emoji) : Picked
    data class Sticker(val id: Long) : Picked
}

/** The emoji picker: your servers' custom emoji, every Unicode emoji by category, search, and (when writing) stickers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPickerSheet(s: Session, channel: Long, withStickers: Boolean, onDismiss: () -> Unit, onPick: (Picked) -> Unit) {
    val ctx: Context = LocalContext.current
    val texts = LocalResources.current
    val table = ctx.container.emoji
    val st = s.store
    val guild = st.channels[channel]?.guildId
    val servers = remember { st.allEmoji() }
    val stickers = remember { if (withStickers) guild?.let { st.guilds[it]?.stickers }?.filter { it.formatType != 3 } ?: emptyList() else emptyList() }
    val cats = buildList {
        if (servers.isNotEmpty()) add("custom" to texts.getString(R.string.tab_servers))
        if (stickers.isNotEmpty()) add("stickers" to texts.getString(R.string.stickers))
        listOf(R.string.cat_smileys, R.string.cat_people, R.string.cat_nature, R.string.cat_food, R.string.cat_travel, R.string.cat_activities, R.string.cat_objects, R.string.cat_symbols, R.string.cat_flags)
            .forEachIndexed { i, id -> add("u$i" to texts.getString(id)) }
    }
    var cat by remember { mutableStateOf(cats.first().first) }
    var q by remember { mutableStateOf("") }
    CtrlBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().height(520.dp).navigationBarsPadding().padding(horizontal = 12.dp)) {
            CtrlTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.find_emoji)) }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true)
            if (q.isBlank()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((k, label) in cats) {
                    val sel = k == cat
                    Text(
                        label, style = MaterialTheme.typography.labelLarge, color = if (sel) CtrlColors.OnAccent else CtrlColors.Text,
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (sel) CtrlColors.Accent else PulseColors.Tile).clickable { cat = k }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            val cell = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
            LazyVerticalGrid(GridCells.Adaptive(46.dp), Modifier.weight(1f)) {
                if (q.isNotBlank()) {
                    val ql = q.trim().lowercase()
                    val custom = servers.flatMap { it.third }.filter { it.name.orEmpty().lowercase().contains(ql) }.take(40)
                    items(custom) { e -> Box(cell.clickable { onPick(Picked.E(e)) }, contentAlignment = Alignment.Center) { EmojiGlyph(s, e, 32.dp) } }
                    items(table.search(ql, 80)) { e -> Box(cell.clickable { onPick(Picked.E(Emoji(name = e.ch))) }, contentAlignment = Alignment.Center) { Text(e.ch, fontSize = 26.sp) } }
                } else when {
                    cat == "custom" -> for ((_, name, list) in servers) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel(name, Modifier.padding(top = 10.dp, bottom = 4.dp, start = 4.dp)) }
                        items(list) { e -> Box(cell.clickable { onPick(Picked.E(e)) }, contentAlignment = Alignment.Center) { EmojiGlyph(s, e, 32.dp) } }
                    }
                    cat == "stickers" -> items(stickers) { sk ->
                        Box(Modifier.size(80.dp).clip(RoundedCornerShape(10.dp)).clickable { onPick(Picked.Sticker(sk.id)) }, contentAlignment = Alignment.Center) {
                            RemoteImage(stickerUrl(s.ep, sk), Modifier.size(72.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit, maxPx = 160, placeholder = androidx.compose.ui.graphics.Color.Transparent)
                        }
                    }
                    else -> {
                        val n = cat.removePrefix("u").toIntOrNull() ?: 0
                        items(table.all.filter { it.category == n }) { e -> Box(cell.clickable { onPick(Picked.E(Emoji(name = e.ch))) }, contentAlignment = Alignment.Center) { Text(e.ch, fontSize = 26.sp) } }
                    }
                }
            }
        }
    }
}

