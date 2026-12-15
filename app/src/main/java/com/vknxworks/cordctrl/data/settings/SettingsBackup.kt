package com.vknxworks.cordctrl.data.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * A CordCtrl settings file, the same format as CordCtrl for Linux's backup (`{"app":"CordCtrl","version":1,
 * "settings":{…}}`, its settings.json fields in snake_case), so a file from either restores on the other. Never the
 * Discord sign-in, PIN or keys, nor what sign-in learned (user agent, build number). Every field is optional, so files
 * from older or newer versions restore what they can. Privacy settings only get stricter.
 */
data class SettingsBackup(
    val version: Int = VERSION,
    val createdAt: String? = null,
    val appVersion: String? = null,
    val notifications: Boolean? = null,
    /** Restoring can only turn this off, never on. */
    val notificationText: Boolean? = null,
    val background: Boolean? = null,
    val enterSends: Boolean? = null,
    val embeds: Boolean? = null,
    val loadMedia: String? = null,
    val autoplayGifs: Boolean? = null,
    val revealSpoilers: Boolean? = null,
    val clock24h: Boolean? = null,
    val compact: Boolean? = null,
    val theme: String? = null,
    val wallpaperColour: Boolean? = null,
    val reduceTransparency: Boolean? = null,
    /** Restoring can only make it sooner. */
    val lockTimeout: String? = null,
    /** Restoring can only turn these on, never off. */
    val hideScreenshots: Boolean? = null,
    val hideRecents: Boolean? = null,
    val lastTab: String? = null,
) {
    companion object {
        const val APP = "CordCtrl"
        const val VERSION = 1
    }
}

class BackupFormatException(val newer: Boolean) : Exception()

object SettingsBackups {
    const val MAX_BYTES = 256 * 1024

    private val json = Json { prettyPrint = true }

    fun from(s: AppSettings, wallpaperColour: Boolean, reduceTransparency: Boolean, appVersion: String, now: String) = SettingsBackup(
        createdAt = now,
        appVersion = appVersion,
        notifications = s.notifications,
        notificationText = s.notificationText,
        background = s.background,
        enterSends = s.enterSends,
        embeds = s.embeds,
        loadMedia = s.loadMedia.key,
        autoplayGifs = s.autoplayGifs,
        revealSpoilers = s.revealSpoilers,
        clock24h = s.clock24h,
        compact = s.compact,
        theme = s.linuxTheme,
        wallpaperColour = wallpaperColour,
        reduceTransparency = reduceTransparency,
        lockTimeout = s.lockTimeout.name,
        hideScreenshots = s.hideScreenshots,
        hideRecents = s.hideRecents,
        lastTab = s.lastTab,
    )

    /** The file's text; the settings object has every field CordCtrl for Linux's Prefs has. */
    fun export(b: SettingsBackup): String {
        val o = buildJsonObject {
            put("app", SettingsBackup.APP)
            put("version", b.version)
            b.createdAt?.let { put("created_at", it) }
            b.appVersion?.let { put("app_version", it) }
            put(
                "settings",
                buildJsonObject {
                    b.theme?.let { put("theme", it) }
                    b.wallpaperColour?.let { put("wallpaper_colour", it) }
                    b.reduceTransparency?.let { put("reduce_transparency", it) }
                    b.lockTimeout?.let { put("lock_timeout", it) }
                    b.notifications?.let { put("notifications", it) }
                    b.notificationText?.let { put("notification_text", it) }
                    b.background?.let { put("background", it) }
                    b.enterSends?.let { put("enter_sends", it) }
                    b.embeds?.let { put("embeds", it) }
                    b.loadMedia?.let { put("load_media", it) }
                    b.autoplayGifs?.let { put("autoplay_gifs", it) }
                    b.revealSpoilers?.let { put("reveal_spoilers", it) }
                    b.clock24h?.let { put("clock_24h", it) }
                    b.compact?.let { put("compact", it) }
                    // What sign-in learns is never in a backup (empty, as the Linux app writes it).
                    put("user_agent", "")
                    put("build_number", 0)
                    put("build_checked", 0)
                    b.lastTab?.let { put("last_tab", it) }
                    b.hideScreenshots?.let { put("hide_screenshots", it) }
                    b.hideRecents?.let { put("hide_recents", it) }
                },
            )
        }
        return json.encodeToString(JsonElement.serializer(), o)
    }

    fun parse(text: String): SettingsBackup {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: throw BackupFormatException(newer = false)
        // The app has to be named in the file itself.
        if ((root["app"] as? JsonPrimitive)?.contentOrNull != SettingsBackup.APP) throw BackupFormatException(newer = false)
        val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: 1
        if (version > SettingsBackup.VERSION) throw BackupFormatException(newer = true)
        val s = root["settings"] as? JsonObject ?: throw BackupFormatException(newer = false)
        fun prim(k: String) = s[k] as? JsonPrimitive
        fun str(k: String) = prim(k)?.takeIf { it.isString }?.contentOrNull
        fun bool(k: String) = prim(k)?.booleanOrNull
        return SettingsBackup(
            version = version,
            createdAt = (root["created_at"] as? JsonPrimitive)?.contentOrNull,
            appVersion = (root["app_version"] as? JsonPrimitive)?.contentOrNull,
            notifications = bool("notifications"),
            notificationText = bool("notification_text"),
            background = bool("background"),
            enterSends = bool("enter_sends"),
            embeds = bool("embeds"),
            loadMedia = str("load_media"),
            autoplayGifs = bool("autoplay_gifs"),
            revealSpoilers = bool("reveal_spoilers"),
            clock24h = bool("clock_24h"),
            compact = bool("compact"),
            theme = str("theme"),
            wallpaperColour = bool("wallpaper_colour"),
            reduceTransparency = bool("reduce_transparency"),
            lockTimeout = str("lock_timeout"),
            hideScreenshots = bool("hide_screenshots"),
            hideRecents = bool("hide_recents"),
            lastTab = str("last_tab"),
        )
    }

    /**
     * [b] applied to [cur]: chat and notification settings are replaced (anything unknown stays as it is); privacy only
     * gets stricter: the file can make "Lock again" sooner, never later, turn the hide switches on, never off, and
     * hide message text in notifications, never show it again.
     */
    fun apply(b: SettingsBackup, cur: AppSettings): AppSettings {
        val lock = LockTimeout.entries.firstOrNull { it.name == b.lockTimeout }
        return cur.copy(
            notifications = b.notifications ?: cur.notifications,
            notificationText = cur.notificationText && b.notificationText != false,
            background = b.background ?: cur.background,
            enterSends = b.enterSends ?: cur.enterSends,
            embeds = b.embeds ?: cur.embeds,
            loadMedia = LoadMedia.entries.firstOrNull { it.key == b.loadMedia } ?: cur.loadMedia,
            autoplayGifs = b.autoplayGifs ?: cur.autoplayGifs,
            revealSpoilers = b.revealSpoilers ?: cur.revealSpoilers,
            clock24h = b.clock24h ?: cur.clock24h,
            compact = b.compact ?: cur.compact,
            linuxTheme = b.theme?.takeIf { it in listOf("system", "light", "dark", "black") } ?: cur.linuxTheme,
            lockTimeout = if (lock != null && lock.ordinal <= cur.lockTimeout.ordinal) lock else cur.lockTimeout,
            hideScreenshots = cur.hideScreenshots || b.hideScreenshots == true,
            hideRecents = cur.hideRecents || b.hideRecents == true,
            lastTab = b.lastTab?.takeIf { it in listOf("servers", "dms", "mentions") } ?: cur.lastTab,
        )
    }
}
