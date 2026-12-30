package com.vknxworks.cordctrl.ui.home

import com.vknxworks.cordctrl.ui.components.textLines
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.cordctrl.R
import com.vknxworks.cordctrl.container
import com.vknxworks.cordctrl.data.Session
import com.vknxworks.cordctrl.data.discord.ChannelType
import com.vknxworks.cordctrl.data.discord.ConnState
import com.vknxworks.cordctrl.data.discord.GuildEntry
import com.vknxworks.cordctrl.data.discord.Markdown
import com.vknxworks.cordctrl.data.discord.Message
import com.vknxworks.cordctrl.data.discord.channelIconUrl
import com.vknxworks.cordctrl.data.discord.mentions
import com.vknxworks.cordctrl.ui.CountBadge
import com.vknxworks.cordctrl.ui.GuildIcon
import com.vknxworks.cordctrl.ui.RemoteImage
import com.vknxworks.cordctrl.ui.Times
import com.vknxworks.cordctrl.ui.UserAvatar
import com.vknxworks.cordctrl.ui.components.CtrlSquareButton
import com.vknxworks.cordctrl.ui.components.ErrorView
import com.vknxworks.cordctrl.ui.components.ListRow
import com.vknxworks.cordctrl.ui.components.LoadingView
import com.vknxworks.cordctrl.ui.components.MenuSheet
import com.vknxworks.cordctrl.ui.components.MessageView
import com.vknxworks.cordctrl.ui.components.PillButton
import com.vknxworks.cordctrl.ui.components.SheetAction
import com.vknxworks.cordctrl.ui.components.TabTitle
import com.vknxworks.cordctrl.ui.components.cardItem
import com.vknxworks.cordctrl.ui.components.listPadding
import com.vknxworks.cordctrl.ui.discordColor
import com.vknxworks.cordctrl.ui.humanize
import com.vknxworks.cordctrl.ui.nav.ChatRoute
import com.vknxworks.cordctrl.ui.nav.DmsRoute
import com.vknxworks.cordctrl.ui.nav.FriendsRoute
import com.vknxworks.cordctrl.ui.nav.GuildRoute
import com.vknxworks.cordctrl.ui.nav.LocalNavigator
import com.vknxworks.cordctrl.ui.nav.MentionsRoute
import com.vknxworks.cordctrl.ui.nav.NotifyChannelRoute
import com.vknxworks.cordctrl.ui.nav.NotifyGuildRoute
import com.vknxworks.cordctrl.ui.nav.ProfileRoute
import com.vknxworks.cordctrl.ui.nav.ServersRoute
import com.vknxworks.cordctrl.ui.nav.rememberTabListState
import com.vknxworks.cordctrl.ui.pl
import com.vknxworks.cordctrl.ui.session
import com.vknxworks.cordctrl.ui.theme.CtrlColors
import com.vknxworks.cordctrl.ui.theme.Gutter
import com.vknxworks.cordctrl.ui.theme.PulseColors
import com.vknxworks.cordctrl.ui.theme.glass
import com.vknxworks.cordctrl.ui.tick
import kotlinx.coroutines.launch

/** "Connecting…" next to the wordmark while the Gateway isn't connected. */
@Composable
fun connLabel(s: Session?): String? {
    s ?: return null
    val st by s.conn.collectAsState()
    if (s.paused) return null
    return when (val v = st) {
        ConnState.Connected -> null
        ConnState.Connecting -> stringResource(R.string.connecting)
        is ConnState.Waiting -> stringResource(R.string.offline_retrying, v.secs.toInt())
        ConnState.AuthFailed -> stringResource(R.string.signed_out)
        ConnState.Stopped -> stringResource(R.string.disconnected)
    }
}

/** Folders opened (by folder ID), kept while CordCtrl runs. */
private val openFolders = mutableStateListOf<Long>()

/** The Servers tab: your servers in your folders' order, with unread (bold), mentions and mutes (dimmed). */
@Composable
fun ServersTab() {
    val s = session() ?: return
    s.tick()
    val nav = LocalNavigator.current
    val st = s.store
    var menu by remember { mutableStateOf<Long?>(null) }
    val entries = st.guildList()
    // Flattened: folders and (when open) their servers.
    val rows = buildList {
        for (e in entries) {
            when (e) {
                is GuildEntry.G -> add(e to false)
                is GuildEntry.Folder -> {
                    add(e to false)
                    if (e.id in openFolders) e.guilds.forEach { add(GuildEntry.G(it) to true) }
                }
            }
        }
    }
    LazyColumn(state = rememberTabListState(ServersRoute), modifier = Modifier.fillMaxSize(), contentPadding = listPadding(0)) {
        item { TabTitle(stringResource(R.string.tab_servers), Modifier.statusBarsPadding(), status = connLabel(s)) }
        if (!st.ready) item { LoadingView() }
        else if (entries.isEmpty()) item { MessageView(Icons.Outlined.Groups, stringResource(R.string.no_servers), stringResource(R.string.no_servers_sub)) }
        itemsIndexed(rows, key = { _, r -> (if (r.first is GuildEntry.Folder) "f" else "g") + when (val e = r.first) { is GuildEntry.G -> e.id; is GuildEntry.Folder -> e.id } }) { i, (e, inFolder) ->
            val m = Modifier.cardItem(i, rows.size)
            when (e) {
                is GuildEntry.G -> {
                    val g = st.guilds[e.id] ?: return@itemsIndexed
                    val (unread, mentions) = st.guildUnread(e.id)
                    val muted = st.guildMuted(e.id)
                    ListRow(
                        g.name, m.then(if (inFolder) Modifier.padding(start = 18.dp) else Modifier),
                        leading = { GuildIcon(g.id, g.name, g.icon, 44.dp) },
                        trailing = { CountBadge(mentions) },
                        bold = unread, dimmed = muted && !unread, divider = i > 0,
                        onLongClick = { menu = e.id },
                        onClick = { nav.navigate(GuildRoute(e.id)) },
                    )
                }
                is GuildEntry.Folder -> {
                    val names = e.guilds.mapNotNull { st.guilds[it]?.name }
                    val (unread, mentions) = e.guilds.map { st.guildUnread(it) }.fold(false to 0) { a, b -> (a.first || b.first) to (a.second + b.second) }
                    val open = e.id in openFolders
                    ListRow(
                        e.name ?: names.joinToString(", "), m,
                        subtitle = LocalContext.current.pl(e.guilds.size.toLong(), R.string.n_servers_one, R.string.n_servers_other),
                        leading = {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(PulseColors.Tile), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Folder, null, Modifier.size(22.dp), tint = e.color?.takeIf { it != 0L }?.let { discordColor(it) } ?: CtrlColors.Text)
                            }
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CountBadge(mentions)
                                Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = CtrlColors.Muted)
                            }
                        },
                        bold = unread, divider = i > 0,
                        onClick = { if (open) openFolders.remove(e.id) else openFolders.add(e.id) },
                    )
                }
            }
        }
    }
    menu?.let { g -> GuildMenu(s, g) { menu = null } }
}

/** What a long press on a server offers. */
@Composable
fun GuildMenu(s: Session, guild: Long, onDismiss: () -> Unit) {
    val nav = LocalNavigator.current
    MenuSheet(s.store.guilds[guild]?.name.orEmpty(), onDismiss) {
        SheetAction(stringResource(R.string.mark_as_read), Icons.Outlined.Check, onClick = { s.ackGuild(guild); onDismiss() })
        SheetAction(stringResource(R.string.notification_settings), Icons.Outlined.NotificationsNone, onClick = { onDismiss(); nav.navigate(NotifyGuildRoute(guild)) })
    }
}

/** One DM's picture: the person (with status) or the group's icon. */
@Composable
fun DmAvatar(s: Session, channel: Long, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val st = s.store
    val ch = st.channels[channel] ?: return
    if (ch.kind == ChannelType.GROUP_DM) {
        val icon = ch.icon
        if (icon != null) RemoteImage(channelIconUrl(s.ep, channel, icon, 80), Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape), maxPx = 96)
        else Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(PulseColors.Tile), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Groups, null, Modifier.size(20.dp), tint = CtrlColors.Text) }
    } else {
        val u = ch.recipientIds.firstOrNull()?.let { st.user(it) }
        if (u != null) UserAvatar(u, size, st.statusOf(u.id))
        else Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(PulseColors.Tile), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Person, null, tint = CtrlColors.Text) }
    }
}

/** The Messages tab: DMs and group DMs, most recent first; a new message starts from your friends list. */
@Composable
fun DmsTab() {
    val s = session() ?: return
    s.tick()
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val st = s.store
    var menu by remember { mutableStateOf<Long?>(null) }
    val ids = st.privateList()
    LazyColumn(state = rememberTabListState(DmsRoute), modifier = Modifier.fillMaxSize(), contentPadding = listPadding(0)) {
        item {
            TabTitle(stringResource(R.string.tab_messages), Modifier.statusBarsPadding(), status = connLabel(s)) {
                CtrlSquareButton(Icons.Outlined.Edit, stringResource(R.string.new_message_title), onClick = { nav.navigate(FriendsRoute) })
            }
        }
        if (!st.ready) item { LoadingView() }
        else if (ids.isEmpty()) item { MessageView(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.no_messages), stringResource(R.string.no_messages_sub)) }
        itemsIndexed(ids, key = { _, id -> id }) { i, id ->
            val ch = st.channels[id] ?: return@itemsIndexed
            val sub = if (ch.kind == ChannelType.GROUP_DM) ctx.pl(ch.recipientIds.size + 1L, R.string.n_members_one, R.string.n_members_other)
            else ch.recipientIds.firstOrNull()?.let { u -> st.presence(u)?.let { p -> p.customStatus()?.state ?: p.activity()?.name } }
            val muted = st.channelMuted(id)
            ListRow(
                st.channelName(id), Modifier.cardItem(i, ids.size),
                subtitle = sub,
                leading = { DmAvatar(s, id) },
                trailing = { CountBadge(st.mentionCount(id)) },
                bold = st.unread(id) && !muted, dimmed = muted, divider = i > 0,
                onLongClick = { menu = id },
                onClick = { nav.navigate(ChatRoute(id)) },
            )
        }
    }
    menu?.let { c -> DmMenu(s, c) { menu = null } }
}

@Composable
private fun DmMenu(s: Session, channel: Long, onDismiss: () -> Unit) {
    val nav = LocalNavigator.current
    val other = s.store.channels[channel]?.takeIf { it.kind == ChannelType.DM }?.recipientIds?.firstOrNull()
    MenuSheet(s.store.channelName(channel), onDismiss) {
        SheetAction(stringResource(R.string.mark_as_read), Icons.Outlined.Check, onClick = { s.ack(channel); onDismiss() })
        SheetAction(stringResource(R.string.notification_settings), Icons.Outlined.NotificationsNone, onClick = { onDismiss(); nav.navigate(NotifyChannelRoute(channel)) })
        if (other != null) SheetAction(stringResource(R.string.profile), Icons.Outlined.Person, onClick = { onDismiss(); nav.navigate(ProfileRoute(other)) })
    }
}

/** A found message as a compact card: where, who, when, what (Mentions, pins, search). */
@Composable
fun MessageCard(s: Session, m: Message, showPlace: Boolean, modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    val ctx = LocalContext.current
    val st = s.store
    val h24 = ctx.container.settings.settings.collectAsState().value.clock24h
    val guild = m.guildId ?: st.channels[m.channelId]?.guildId
    Column(
        modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 5.dp).glass(RoundedCornerShape(22.dp))
            .clickable { nav.navigate(ChatRoute(m.channelId, m.id)) }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showPlace) {
            val place = if (guild != null) "#${st.channelName(m.channelId)} · ${st.guilds[guild]?.name.orEmpty()}" else st.channelName(m.channelId)
            Text(place, style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, maxLines = textLines(1), overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(m.author, 28.dp)
            Spacer(Modifier.width(8.dp))
            Text(st.displayName(guild, m.author.id), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = textLines(1), overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            Text(Times.message(ctx, m.timeMs(), h24), style = MaterialTheme.typography.labelSmall, color = CtrlColors.Muted)
        }
        var text = Markdown.plain(Markdown.parse(m.content), st.names(guild))
        if (text.isBlank() && m.attachments.isNotEmpty()) text = m.attachments.joinToString(", ") { it.filename }
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = textLines(6), overflow = TextOverflow.Ellipsis)
    }
}

/** The Mentions tab (Discord's inbox): recent messages that mention you, newest first. */
@Composable
fun MentionsTab() {
    val s = session() ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = remember { mutableStateListOf<Message>() }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var more by remember { mutableStateOf(false) }
    fun load(fresh: Boolean) {
        if (loading) return
        loading = true
        if (fresh) error = null
        val before = if (fresh) null else list.lastOrNull()?.id
        scope.launch {
            runCatching { s.rest.mentions(before) }
                .onSuccess { msgs ->
                    if (fresh) list.clear()
                    list.addAll(msgs)
                    more = msgs.size >= 25
                }
                .onFailure { error = ctx.humanize(it) }
            loading = false
        }
    }
    // Loads on each visit (mentions come and go).
    LaunchedEffect(Unit) { load(true) }
    LazyColumn(state = rememberTabListState(MentionsRoute), modifier = Modifier.fillMaxSize(), contentPadding = listPadding(0)) {
        item {
            TabTitle(stringResource(R.string.tab_mentions), Modifier.statusBarsPadding(), status = connLabel(s)) {
                CtrlSquareButton(Icons.Outlined.Refresh, stringResource(R.string.refresh), onClick = { load(true) })
            }
        }
        when {
            error != null && list.isEmpty() -> item { ErrorView(error!!) { load(true) } }
            loading && list.isEmpty() -> item { LoadingView() }
            list.isEmpty() -> item { MessageView(Icons.Outlined.AlternateEmail, stringResource(R.string.no_mentions), stringResource(R.string.no_mentions_sub)) }
        }
        itemsIndexed(list, key = { _, m -> m.id }) { _, m -> MessageCard(s, m, true) }
        if (more) item {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                if (loading) LoadingView() else PillButton(stringResource(R.string.load_more), { load(false) })
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

