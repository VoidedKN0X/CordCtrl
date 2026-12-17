package com.vknxworks.cordctrl.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import com.vknxworks.cordctrl.MainActivity
import com.vknxworks.cordctrl.R
import com.vknxworks.cordctrl.data.Session
import com.vknxworks.cordctrl.data.discord.Markdown
import com.vknxworks.cordctrl.data.discord.Message
import com.vknxworks.cordctrl.data.discord.Notify
import com.vknxworks.cordctrl.data.discord.Store
import com.vknxworks.cordctrl.data.discord.avatarUrl
import com.vknxworks.cordctrl.ui.lock.AppLock
import kotlinx.coroutines.launch

/**
 * Notifications: a message that your Discord notification settings say should notify (worked out in Store, as Discord's
 * apps do) becomes a phone notification, one per channel with its latest lines; reading the channel here or on another
 * device takes it away. Incoming DM calls are announced (CordCtrl can't answer them).
 */
class Notifier(private val ctx: Context, private val container: com.vknxworks.cordctrl.AppContainer) {
    private val nm = ctx.getSystemService(NotificationManager::class.java)
    private val lines = HashMap<Long, MutableList<String>>()

    fun channels() {
        nm.createNotificationChannel(NotificationChannel(CH_MENTIONS, ctx.getString(R.string.ch_mentions), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_MESSAGES, ctx.getString(R.string.ch_messages), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_CALLS, ctx.getString(R.string.ch_calls), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_SERVICE, ctx.getString(R.string.ch_service), NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
    }

    fun allowed(): Boolean = ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun open(target: String, code: Int): PendingIntent = PendingIntent.getActivity(
        ctx, code,
        Intent(ctx, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN).putExtra(MainActivity.EXTRA_TARGET, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun markRead(channel: Long): PendingIntent = PendingIntent.getBroadcast(
        ctx, channel.hashCode(),
        Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.MARK_READ).putExtra(ActionReceiver.EXTRA_CHANNEL, channel),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Shows (or updates) the notification for a message. */
    fun message(s: Session, m: Message, kind: Notify) {
        val prefs = container.settings.settings.value
        if (!prefs.notifications || kind == Notify.No || !allowed()) return
        val store = s.store
        val ch = store.channels[m.channelId]
        val guild = m.guildId ?: ch?.guildId
        val author = store.displayName(guild, m.author.id)
        val private = guild == null
        val group = ch?.kind == 3
        val title = when {
            guild != null -> "#${store.channelName(m.channelId)} · ${store.guilds[guild]?.name.orEmpty()}"
            group -> store.channelName(m.channelId)
            else -> author
        }
        val hide = !prefs.notificationText || (container.vault.enabled && !AppLock.unlocked)
        var text = Markdown.plain(Markdown.parse(m.content), store.names(guild))
        if (text.isBlank()) text = ctx.getString(
            when {
                m.attachments.isNotEmpty() -> R.string.sent_file
                m.stickerItems.isNotEmpty() -> R.string.sent_sticker
                m.embeds.isNotEmpty() -> R.string.sent_embed
                m.kind == 3 -> R.string.started_call
                else -> R.string.sent_message
            },
        )
        text = text.take(300)
        val line = if (private && !group) text else "$author: $text"
        val list = lines.getOrPut(m.channelId) { mutableListOf() }
        list += line
        while (list.size > 4) list.removeAt(0)
        val high = kind == Notify.Mention || private
        val b = Notification.Builder(ctx, if (high) CH_MENTIONS else CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setWhen(m.timeMs())
            .setShowWhen(true)
            .setContentIntent(open("channel/${m.channelId}/${m.id}", m.channelId.hashCode()))
            .addAction(Notification.Action.Builder(null, ctx.getString(R.string.mark_as_read), markRead(m.channelId)).build())
        // On a locked phone only "New message" shows, not who wrote what (the phone's own setting can hide even that).
        b.setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(Notification.Builder(ctx, if (high) CH_MENTIONS else CH_MESSAGES).setSmallIcon(R.drawable.ic_notification).setContentTitle(ctx.getString(R.string.app_name)).setContentText(ctx.getString(R.string.new_message)).build())
        if (hide) {
            b.setContentTitle(ctx.getString(R.string.app_name)).setContentText(ctx.getString(if (kind == Notify.Mention) R.string.new_mention else R.string.new_message))
        } else {
            b.setContentTitle(title).setContentText(list.last()).setStyle(Notification.InboxStyle().also { st -> list.forEach { st.addLine(it) } })
            val url = avatarUrl(s.ep, m.author, 128)
            val f = container.images.diskPath(url)
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.let { b.setLargeIcon(it) } else s.scope.launch { container.images.load(url, 128) }
        }
        runCatching { nm.notify(tag(m.channelId), 0, b.build()) }
    }

    /** Someone is calling you in a DM: CordCtrl can't answer (no voice), but tells you. */
    fun call(store: Store, channel: Long, ringing: Boolean) {
        val t = "call-$channel"
        if (!ringing || !container.settings.settings.value.notifications || !allowed()) {
            runCatching { nm.cancel(t, 0) }
            return
        }
        val n = Notification.Builder(ctx, CH_CALLS)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(Notification.CATEGORY_CALL)
            .setContentTitle(ctx.getString(R.string.is_calling, store.channelName(channel)))
            .setContentText(ctx.getString(R.string.answer_in_discord))
            .setAutoCancel(true)
            .setContentIntent(open("channel/$channel", channel.hashCode() + 1))
            .build()
        runCatching { nm.notify(t, 0, n) }
    }

    private fun tag(channel: Long) = "channel-$channel"

    /** The channel was read (here or elsewhere): its notification goes. */
    fun withdraw(channel: Long) {
        lines.remove(channel)
        runCatching { nm.cancel(tag(channel), 0) }
    }

    /** Every notification CordCtrl posted goes (sign out). */
    fun withdrawAll() {
        lines.clear()
        runCatching { nm.activeNotifications.filter { it.id == 0 && it.tag != null }.forEach { nm.cancel(it.tag, it.id) } }
    }

    fun serviceNotification(): Notification = Notification.Builder(ctx, CH_SERVICE)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(ctx.getString(R.string.service_title))
        .setContentText(ctx.getString(R.string.service_text))
        .setOngoing(true)
        .setContentIntent(open("servers", 1))
        .build()

    companion object {
        const val CH_MENTIONS = "mentions"
        const val CH_MESSAGES = "messages"
        const val CH_CALLS = "calls"
        const val CH_SERVICE = "service"
        const val SERVICE_ID = 4711
    }
}
