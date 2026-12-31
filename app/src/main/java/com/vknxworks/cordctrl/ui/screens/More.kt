package com.vknxworks.cordctrl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vknxworks.cordctrl.R
import com.vknxworks.cordctrl.data.Session
import com.vknxworks.cordctrl.data.discord.ChannelOverride
import com.vknxworks.cordctrl.data.discord.Command
import com.vknxworks.cordctrl.data.discord.CommandIndex
import com.vknxworks.cordctrl.data.discord.CommandOption
import com.vknxworks.cordctrl.data.discord.DJson
import com.vknxworks.cordctrl.data.discord.Profile
import com.vknxworks.cordctrl.data.discord.Snowflake
import com.vknxworks.cordctrl.data.discord.UserGuildSettings
import com.vknxworks.cordctrl.data.discord.bannerUrl
import com.vknxworks.cordctrl.data.discord.commandIndex
import com.vknxworks.cordctrl.data.discord.guildSettings
import com.vknxworks.cordctrl.data.discord.interact
import com.vknxworks.cordctrl.data.discord.jsonOf
import com.vknxworks.cordctrl.data.discord.muteActive
import com.vknxworks.cordctrl.data.discord.parseTimeMs
import com.vknxworks.cordctrl.data.discord.profile
import com.vknxworks.cordctrl.data.discord.toJson
import com.vknxworks.cordctrl.ui.Times
import com.vknxworks.cordctrl.ui.UserAvatar
import com.vknxworks.cordctrl.ui.chat.RichText
import com.vknxworks.cordctrl.ui.components.ChoiceSheet
import com.vknxworks.cordctrl.ui.components.CtrlBottomSheet
import com.vknxworks.cordctrl.ui.components.CtrlTextField
import com.vknxworks.cordctrl.ui.components.ErrorView
import com.vknxworks.cordctrl.ui.components.Group
import com.vknxworks.cordctrl.ui.components.GroupChoice
import com.vknxworks.cordctrl.ui.components.GroupRow
import com.vknxworks.cordctrl.ui.components.GroupSwitch
import com.vknxworks.cordctrl.ui.components.ListRow
import com.vknxworks.cordctrl.ui.components.LoadingView
import com.vknxworks.cordctrl.ui.components.MessageView
import com.vknxworks.cordctrl.ui.components.PillButton
import com.vknxworks.cordctrl.ui.components.ScreenTopBar
import com.vknxworks.cordctrl.ui.components.SectionLabel
import com.vknxworks.cordctrl.ui.discordColor
import com.vknxworks.cordctrl.ui.humanize
import com.vknxworks.cordctrl.ui.nav.ChatRoute
import com.vknxworks.cordctrl.ui.nav.LocalNavigator
import com.vknxworks.cordctrl.ui.nav.NotifyGuildRoute
import com.vknxworks.cordctrl.ui.session
import com.vknxworks.cordctrl.ui.theme.CtrlColors
import com.vknxworks.cordctrl.ui.theme.Gutter
import com.vknxworks.cordctrl.ui.theme.PulseColors
import com.vknxworks.cordctrl.ui.theme.glass
import com.vknxworks.cordctrl.ui.tick
import com.vknxworks.cordctrl.ui.toast
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

/**
 * Someone's profile: picture and banner colour, names, status and activity, pronouns, bio, their roles in this server,
 * since when they're a member, mutual servers, and a button to message them.
 */
@Composable
fun ProfileScreen(user: Long, guild: Long?) {
    val s = session() ?: return
    s.tick()
    val ctx = LocalContext.current
    val texts = LocalResources.current
    val nav = LocalNavigator.current
    val st = s.store
    var profile by remember { mutableStateOf<Profile?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(user, guild) {
        runCatching { s.rest.profile(user, guild) }.onSuccess { profile = it }.onFailure { error = ctx.humanize(it) }
        loaded = true
    }
    val u = profile?.user ?: st.user(user) ?: com.vknxworks.cordctrl.data.discord.User(id = user)
    val extra = profile?.userProfile
    val gextra = profile?.guildMemberProfile
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(st.displayName(guild, user))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            // Banner: their colour (or picture).
            Box(Modifier.fillMaxWidth().padding(horizontal = Gutter).height(96.dp).clip(RoundedCornerShape(22.dp)).background((gextra?.accentColor ?: extra?.accentColor ?: u.accentColor)?.let { discordColor(it) } ?: PulseColors.Tile)) {
                (extra?.banner ?: u.banner)?.let { h -> com.vknxworks.cordctrl.ui.RemoteImage(bannerUrl(s.ep, u.id, h), Modifier.fillMaxSize(), maxPx = 600) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Gutter + 12.dp).offset(y = (-28).dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.clip(CircleShape).background(CtrlColors.Background).padding(4.dp)) { UserAvatar(u, 80.dp, st.statusOf(u.id)) }
            }
            Column(Modifier.padding(horizontal = Gutter + 4.dp).offset(y = (-20).dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(st.displayName(guild, u.id), style = MaterialTheme.typography.headlineSmall)
                Text(u.tag(), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                (gextra?.pronouns ?: extra?.pronouns)?.takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted) }
            }
            st.presence(u.id)?.let { p ->
                Column(Modifier.padding(horizontal = Gutter + 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    p.customStatus()?.let { cs ->
                        val emoji = cs.emoji?.takeIf { it.id == null }?.name.orEmpty()
                        Text("$emoji ${cs.state.orEmpty()}".trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                    p.activity()?.let { a ->
                        val what = when (a.kind) {
                            0 -> texts.getString(R.string.playing, a.name)
                            1 -> texts.getString(R.string.streaming, a.name)
                            2 -> texts.getString(R.string.listening, a.name)
                            3 -> texts.getString(R.string.watching, a.name)
                            5 -> texts.getString(R.string.competing, a.name)
                            else -> a.name
                        }
                        Text(listOfNotNull(what, a.details, a.state).joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                    }
                }
            }
            if (!loaded) LoadingView()
            error?.let { Text(it, color = CtrlColors.Error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 6.dp)) }
            val bio = gextra?.bio?.takeIf { it.isNotEmpty() } ?: extra?.bio?.takeIf { it.isNotEmpty() }
            if (bio != null) Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp).glass(RoundedCornerShape(22.dp)).padding(16.dp)) {
                SectionLabel(stringResource(R.string.about_me))
                Spacer(Modifier.size(6.dp))
                RichText(bio, s, guild, style = MaterialTheme.typography.bodyMedium)
            }
            if (guild != null) {
                val roles = st.memberRoles(guild, u.id).filter { it.id != guild }
                if (roles.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.roles), Modifier.padding(start = Gutter + 16.dp, top = 10.dp, bottom = 6.dp))
                    FlowRow(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in roles) Row(Modifier.clip(RoundedCornerShape(10.dp)).background(PulseColors.Tile).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(if (r.colour() != 0L) discordColor(r.colour()) else CtrlColors.Muted))
                            Spacer(Modifier.width(6.dp))
                            Text(r.name, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Group {
                GroupRow(stringResource(R.string.discord_member_since), Times.date(Snowflake.timeMs(u.id)), Icons.Outlined.CalendarMonth)
                parseTimeMs(profile?.guildMember?.joinedAt)?.let { GroupRow(stringResource(R.string.server_member_since), Times.date(it), Icons.Outlined.Home) }
                val mutual = profile?.mutualGuilds?.mapNotNull { st.guilds[it.id]?.name } ?: emptyList()
                if (mutual.isNotEmpty()) GroupRow(stringResource(R.string.mutual_servers), mutual.joinToString(", "), Icons.Outlined.Groups)
            }
            if (u.id != s.me()) PillButton(
                stringResource(R.string.message_button), { s.scope.launch { openDm(s, ctx, user)?.let { nav.navigate(ChatRoute(it)) } } },
                Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp), icon = Icons.AutoMirrored.Outlined.Chat,
            )
        }
    }
}

// ------------------------------------------------------------------ notification settings

/** Mute lengths in minutes (0: until turned back on). */
private val muteLengths = listOf(15 to R.string.for_15m, 60 to R.string.for_1h, 180 to R.string.for_3h, 480 to R.string.for_8h, 1440 to R.string.for_24h, 0 to R.string.until_back_on)

private fun muteConfig(minutes: Int): Map<String, Any?> =
    if (minutes == 0) mapOf("selected_time_window" to -1, "end_time" to null)
    else mapOf("selected_time_window" to minutes * 60, "end_time" to Instant.now().plusSeconds(minutes * 60L).toString())

/** Changes your Discord notification settings (on Discord itself, so they hold everywhere). */
private fun save(s: Session, ctx: android.content.Context, guild: Long?, body: Map<String, Any?>) {
    s.scope.launch {
        runCatching { s.rest.guildSettings(guild, toJson(body)) }
            .onSuccess { s.applyLocal("USER_GUILD_SETTINGS_UPDATE", it) }
            .onFailure { ctx.toast(ctx.humanize(it)) }
    }
}

@Composable
private fun levels(withDefault: Boolean): List<Pair<Int, String>> = buildList {
    add(0 to stringResource(R.string.all_messages))
    add(1 to stringResource(R.string.only_mentions))
    add(2 to stringResource(R.string.nothing))
    if (withDefault) add(3 to stringResource(R.string.use_server_setting))
}

@Composable
private fun MuteGroup(title: String, muted: Boolean, until: Long?, onMute: (Int) -> Unit, onUnmute: () -> Unit) {
    val ctx = LocalContext.current
    var choose by remember { mutableStateOf(false) }
    Group(stringResource(R.string.mute), footer = stringResource(R.string.mute_footer)) {
        GroupRow(
            if (muted) stringResource(R.string.unmute) else title,
            when {
                muted && until != null -> stringResource(R.string.muted_until, Times.message(ctx, until, true))
                muted -> stringResource(R.string.muted)
                else -> null
            },
            Icons.Outlined.VolumeOff,
            onClick = { if (muted) onUnmute() else choose = true },
        )
    }
    if (choose) ChoiceSheet(title, muteLengths.map { it.first to stringResource(it.second) }, null, onDismiss = { choose = false }) { choose = false; onMute(it) }
}

/** A server's notification settings (null: your DM settings). */
@Composable
fun NotifyGuildScreen(guild: Long?) {
    val s = session() ?: return
    s.tick()
    val ctx = LocalContext.current
    val nav = LocalNavigator.current
    val st = s.store
    val set = st.guildSettings[guild] ?: UserGuildSettings(guildId = guild)
    val name = guild?.let { st.guilds[it]?.name } ?: stringResource(R.string.direct_messages)
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(name)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            if (guild != null) {
                val level = if (set.messageNotifications == 3) st.guilds[guild]?.defaultNotifications ?: 0 else set.messageNotifications
                Group(stringResource(R.string.notify_me_about), footer = stringResource(R.string.notify_footer)) {
                    GroupChoice(stringResource(R.string.messages), levels(false), level, Icons.Outlined.NotificationsNone) { save(s, ctx, guild, mapOf("message_notifications" to it)) }
                    GroupSwitch(stringResource(R.string.suppress_everyone), checked = set.suppressEveryone, icon = Icons.Outlined.AlternateEmail) { save(s, ctx, guild, mapOf("suppress_everyone" to it)) }
                    GroupSwitch(stringResource(R.string.suppress_roles), checked = set.suppressRoles, icon = Icons.Outlined.Groups) { save(s, ctx, guild, mapOf("suppress_roles" to it)) }
                    GroupSwitch(stringResource(R.string.mute_events), checked = set.muteScheduledEvents, icon = Icons.Outlined.EventBusy) { save(s, ctx, guild, mapOf("mute_scheduled_events" to it)) }
                }
            }
            val muted = muteActive(set.muted, set.muteConfig, System.currentTimeMillis())
            MuteGroup(
                stringResource(if (guild != null) R.string.mute_server else R.string.mute_all_dms), muted, parseTimeMs(set.muteConfig?.endTime)?.takeIf { muted },
                onMute = { save(s, ctx, guild, mapOf("muted" to true, "mute_config" to muteConfig(it))); nav.back() },
                onUnmute = { save(s, ctx, guild, mapOf("muted" to false, "mute_config" to null)); nav.back() },
            )
        }
    }
}

/** A channel's (or DM's) own notification settings. */
@Composable
fun NotifyChannelScreen(channel: Long) {
    val s = session() ?: return
    s.tick()
    val ctx = LocalContext.current
    val nav = LocalNavigator.current
    val st = s.store
    val ch = st.channels[channel]
    val guild = ch?.guildId
    val private = ch?.isPrivate() == true
    val ov = st.guildSettings[guild]?.channelOverrides?.firstOrNull { it.channelId == channel } ?: ChannelOverride(channelId = channel)
    val key = channel.toString()
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(if (private) st.channelName(channel) else "#${st.channelName(channel)}")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            if (!private) Group(stringResource(R.string.notify_me_about)) {
                GroupChoice(stringResource(R.string.messages), levels(true), ov.messageNotifications, Icons.Outlined.NotificationsNone) {
                    save(s, ctx, guild, mapOf("channel_overrides" to mapOf(key to mapOf("message_notifications" to it))))
                }
            }
            val muted = muteActive(ov.muted, ov.muteConfig, System.currentTimeMillis())
            MuteGroup(
                stringResource(if (private) R.string.mute_conversation else R.string.mute_channel), muted, null,
                onMute = { save(s, ctx, guild, mapOf("channel_overrides" to mapOf(key to mapOf("muted" to true, "mute_config" to muteConfig(it))))); nav.back() },
                onUnmute = { save(s, ctx, guild, mapOf("channel_overrides" to mapOf(key to mapOf("muted" to false, "mute_config" to null)))); nav.back() },
            )
            if (guild != null) Group {
                GroupRow(stringResource(R.string.server_notification_settings), icon = Icons.Outlined.Groups, showChevron = true, onClick = { nav.navigate(NotifyGuildRoute(guild)) })
            }
        }
    }
}

// ------------------------------------------------------------------ slash commands

/** The slash commands usable in a channel (from its apps); tap one to run it. */
@Composable
fun CommandsScreen(channel: Long) {
    val s = session() ?: return
    val ctx = LocalContext.current
    val guild = s.store.channels[channel]?.guildId
    var idx by remember { mutableStateOf<CommandIndex?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf<Pair<Command, String>?>(null) }
    LaunchedEffect(channel) { runCatching { s.rest.commandIndex(guild, channel) }.onSuccess { idx = it }.onFailure { error = ctx.humanize(it) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.slash_commands))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            val i = idx
            when {
                error != null -> ErrorView(error!!)
                i == null -> LoadingView()
                i.applicationCommands.isEmpty() -> MessageView(Icons.Outlined.Terminal, stringResource(R.string.no_commands))
                else -> for (app in i.applications) {
                    val cmds = i.applicationCommands.filter { it.applicationId == app.id && it.kind == 1 }
                    if (cmds.isEmpty()) continue
                    Group(app.name) {
                        cmds.forEachIndexed { n, c -> ListRow("/${c.name}", subtitle = c.description, divider = n > 0, onClick = { running = c to app.name }) }
                    }
                }
            }
        }
    }
    running?.let { (c, app) -> CommandForm(s, channel, c, app) { running = null } }
}

/** The form for a command's options (after picking a subcommand), then running it as the web client does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandForm(s: Session, channel: Long, cmd: Command, app: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val texts = LocalResources.current
    // A command with subcommands: pick one first.
    val flat = remember(cmd) {
        buildList {
            for (o in cmd.options.filter { it.kind == 1 || it.kind == 2 }) {
                if (o.kind == 2) o.options.filter { it.kind == 1 }.forEach { add(listOf(o.name, it.name) to it) } else add(listOf(o.name) to o)
            }
        }
    }
    var picked by remember { mutableStateOf(if (flat.isEmpty()) emptyList<String>() to cmd.options else null as Pair<List<String>, List<CommandOption>>?) }
    val p = picked
    if (p == null) {
        ChoiceSheet("/${cmd.name}", flat.mapIndexed { i, (path, o) -> i to "/${cmd.name} ${path.joinToString(" ")} — ${o.description}" }, null, onDismiss = onDismiss) { i ->
            picked = flat[i].first to flat[i].second.options
        }
        return
    }
    val (path, options) = p
    val values = remember { mutableStateMapOf<String, JsonElement>() }
    val st = s.store
    val guild = st.channels[channel]?.guildId
    var choosing by remember { mutableStateOf<CommandOption?>(null) }
    CtrlBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("/${cmd.name} ${path.joinToString(" ")}".trim(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            Text("${cmd.description} · $app", style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = 24.dp))
            val fields = options.filter { it.kind != 11 }
            if (fields.isNotEmpty()) Group {
                for (o in fields) {
                    val title = if (o.required) "${o.name} *" else o.name
                    when {
                        o.choices.isNotEmpty() || o.kind in 6..9 -> GroupRow(title, values[o.name]?.let { v -> optionLabel(s, guild, o, v) } ?: stringResource(R.string.not_set), showChevron = true, onClick = { choosing = o })
                        o.kind == 5 -> GroupSwitch(title, o.description, checked = (values[o.name] as? JsonPrimitive)?.content == "true") { values[o.name] = JsonPrimitive(it) }
                        else -> Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            var t by remember(o.name) { mutableStateOf((values[o.name] as? JsonPrimitive)?.content.orEmpty()) }
                            CtrlTextField(
                                t, {
                                    t = it
                                    if (it.isEmpty()) values.remove(o.name) else values[o.name] = when (o.kind) {
                                        4 -> it.trim().toLongOrNull()?.let { n -> JsonPrimitive(n) } ?: JsonNull
                                        10 -> it.trim().toDoubleOrNull()?.let { n -> JsonPrimitive(n) } ?: JsonNull
                                        else -> JsonPrimitive(it)
                                    }
                                },
                                Modifier.fillMaxWidth(), label = { Text(title) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = if (o.kind == 4 || o.kind == 10) KeyboardType.Number else KeyboardType.Text),
                            )
                        }
                    }
                }
            }
            if (options.any { it.kind == 11 }) Text(stringResource(R.string.no_file_options), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = 24.dp))
            PillButton(stringResource(R.string.run), {
                val opts = mutableListOf<Map<String, Any?>>()
                for (o in fields) {
                    val v = values[o.name]?.takeIf { it !is JsonNull }
                    if (v != null) opts += mapOf("type" to o.kind, "name" to o.name, "value" to v)
                    else if (o.required) {
                        ctx.toast(texts.getString(R.string.fill_in, o.name))
                        return@PillButton
                    }
                }
                // Subcommands wrap the options.
                var wrapped: Any = opts
                for (i in path.indices.reversed()) wrapped = listOf(mapOf("type" to if (i == path.size - 1) 1 else 2, "name" to path[i], "options" to wrapped))
                val payload = linkedMapOf<String, Any?>(
                    "type" to 2,
                    "application_id" to cmd.applicationId.toString(),
                    "channel_id" to channel.toString(),
                    "session_id" to st.sessionId,
                    "data" to linkedMapOf(
                        "version" to cmd.version.toString(),
                        "id" to cmd.id.toString(),
                        "name" to cmd.name,
                        "type" to 1,
                        "options" to wrapped,
                        "application_command" to DJson.encodeToJsonElement(Command.serializer(), cmd),
                        "attachments" to emptyList<Any>(),
                    ),
                    "nonce" to Snowflake.nonce(),
                    "analytics_location" to "slash_ui",
                )
                guild?.let { payload["guild_id"] = it.toString() }
                onDismiss()
                s.scope.launch { runCatching { s.rest.interact(jsonOf(*payload.toList().toTypedArray())) }.onFailure { ctx.toast(ctx.humanize(it)) } }
            }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), icon = Icons.Outlined.PlayArrow)
        }
    }
    choosing?.let { o ->
        val opts: List<Pair<JsonElement, String>> = when {
            o.choices.isNotEmpty() -> o.choices.mapNotNull { c -> c.value?.let { it to c.name } }
            o.kind == 7 -> guild?.let { g -> st.sections(g).flatMap { it.channels }.map { JsonPrimitive(it.id.toString()) to "#${it.name.orEmpty()}" } } ?: emptyList()
            o.kind == 8 -> guild?.let { g -> st.guilds[g]?.roles?.filter { it.id != g }?.map { JsonPrimitive(it.id.toString()) to "@${it.name}" } } ?: emptyList()
            else -> st.findMembers(guild, channel, "", 50).map { JsonPrimitive(it.toString()) to st.displayName(guild, it) }
        }
        ChoiceSheet(o.name, listOf<Pair<JsonElement?, String>>(null to stringResource(R.string.not_set)) + opts, values[o.name], onDismiss = { choosing = null }) { v ->
            if (v == null) values.remove(o.name) else values[o.name] = v
            choosing = null
        }
    }
}

private fun optionLabel(s: Session, guild: Long?, o: CommandOption, v: JsonElement): String {
    o.choices.firstOrNull { it.value == v }?.let { return it.name }
    val id = (v as? JsonPrimitive)?.content?.toLongOrNull() ?: return v.toString()
    return when (o.kind) {
        7 -> "#" + s.store.channelName(id)
        8 -> "@" + (s.store.role(guild, id)?.name ?: "?")
        else -> s.store.displayName(guild, id)
    }
}

