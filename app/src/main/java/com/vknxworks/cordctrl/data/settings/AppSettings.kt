package com.vknxworks.cordctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.cordctrl.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

/** Only for [SettingsRepository.safe]: nothing else reads or writes it. */
private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "cordctrl")

/** How long CordCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** When pictures and previews load: always, not on metered (mobile) connections, or only when tapped. Keys as on Linux. */
enum class LoadMedia(val key: String, @StringRes val label: Int) {
    ALWAYS("always", R.string.media_always),
    WIFI("wifi", R.string.media_wifi),
    TAP("tap", R.string.media_tap),
}

/**
 * CordCtrl's own settings: the same ones as CordCtrl for Linux (its settings.json fields) plus the series' privacy
 * switches. Nothing secret is in here: the Discord token is sealed separately (data/Account.kt).
 */
data class AppSettings(
    /** Notifications on this phone (your Discord settings decide which messages notify). */
    val notifications: Boolean = true,
    /** Show who wrote what in notifications (off: "New message"). Hidden anyway while CordCtrl is locked. */
    val notificationText: Boolean = true,
    /** Keep the connection open in the background (a foreground service) for notifications. */
    val background: Boolean = true,
    /** The Enter key sends (otherwise it starts a new line; the send button sends). */
    val enterSends: Boolean = false,
    /** Link previews (embeds) under messages. */
    val embeds: Boolean = true,
    val loadMedia: LoadMedia = LoadMedia.ALWAYS,
    /** GIFs and animated stickers play by themselves. */
    val autoplayGifs: Boolean = true,
    /** Spoilers show right away (otherwise tap to reveal). */
    val revealSpoilers: Boolean = false,
    /** 24-hour times. */
    val clock24h: Boolean = true,
    /** Smaller message layout: no avatars, names inline. */
    val compact: Boolean = false,
    /** CordCtrl for Linux's theme choice; Android follows the phone's dark theme, but backups keep it for Linux. */
    val linuxTheme: String = "system",
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE (screenshots, recordings and the Recents preview). */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": the Recents view shows a blank card. */
    val hideRecents: Boolean = false,
    /** The web view's user agent, sent as the web client's (Discord saw it at sign-in). Not secret. */
    val userAgent: String = "",
    /** The web client's build number and when it was last checked (Unix seconds). */
    val buildNumber: Int = 0,
    val buildChecked: Long = 0,
    /** The tab shown last ("servers", "dms", "mentions"). */
    val lastTab: String = "servers",
)

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val notifications = booleanPreferencesKey("notifications")
        val notificationText = booleanPreferencesKey("notification_text")
        val background = booleanPreferencesKey("background")
        val enterSends = booleanPreferencesKey("enter_sends")
        val embeds = booleanPreferencesKey("embeds")
        val loadMedia = stringPreferencesKey("load_media")
        val autoplayGifs = booleanPreferencesKey("autoplay_gifs")
        val revealSpoilers = booleanPreferencesKey("reveal_spoilers")
        val clock24h = booleanPreferencesKey("clock_24h")
        val compact = booleanPreferencesKey("compact")
        val linuxTheme = stringPreferencesKey("theme")
        val lockTimeout = stringPreferencesKey("lock_timeout")
        val hideScreenshots = booleanPreferencesKey("hide_screenshots")
        val hideRecents = booleanPreferencesKey("hide_recents")
        val userAgent = stringPreferencesKey("user_agent")
        val buildNumber = intPreferencesKey("build_number")
        val buildChecked = longPreferencesKey("build_checked")
        val lastTab = stringPreferencesKey("last_tab")
    }

    /** The saved settings; while they can't be read, the defaults with everything that hides something on. */
    val safe = SafePrefs(context.appDataStore, File(context.filesDir, "datastore/cordctrl.preferences_pb")) {
        it[K.hideScreenshots] = true
        it[K.hideRecents] = true
        it[K.notificationText] = false
        it[K.loadMedia] = LoadMedia.TAP.key
    }

    private val prefs: Flow<Preferences> = safe.dataOrCautious

    private val current = MutableStateFlow(safe.cautious.toSettings())
    private val read = MutableStateFlow(false)

    /** The settings; the defaults until the saved ones have been read (see [loaded]). */
    val settings: StateFlow<AppSettings> = current

    /** True once the saved settings have been read from storage. */
    val loaded: StateFlow<Boolean> = read

    init {
        scope.launch {
            prefs.map { it.toSettings() }.collect { s ->
                current.value = s
                read.value = true
            }
        }
    }

    /** The saved settings for a settings file; null while they can't be read. See [SafePrefs.own]. */
    suspend fun ownOrNull(): AppSettings? = safe.own()?.toSettings()

    private fun Preferences.toSettings() = AppSettings(
        notifications = this[K.notifications] ?: true,
        notificationText = this[K.notificationText] ?: true,
        background = this[K.background] ?: true,
        enterSends = this[K.enterSends] ?: false,
        embeds = this[K.embeds] ?: true,
        loadMedia = LoadMedia.entries.firstOrNull { it.key == this[K.loadMedia] } ?: LoadMedia.ALWAYS,
        autoplayGifs = this[K.autoplayGifs] ?: true,
        revealSpoilers = this[K.revealSpoilers] ?: false,
        clock24h = this[K.clock24h] ?: true,
        compact = this[K.compact] ?: false,
        linuxTheme = this[K.linuxTheme] ?: "system",
        lockTimeout = enumOr(this[K.lockTimeout], LockTimeout.IMMEDIATELY),
        hideScreenshots = this[K.hideScreenshots] ?: false,
        hideRecents = this[K.hideRecents] ?: false,
        userAgent = this[K.userAgent] ?: "",
        buildNumber = this[K.buildNumber] ?: 0,
        buildChecked = this[K.buildChecked] ?: 0,
        lastTab = this[K.lastTab] ?: "servers",
    )

    /** Something the app remembers by itself (the tab shown last): while the settings can't be read, that isn't worth a word. */
    suspend fun remember(transform: (AppSettings) -> AppSettings) {
        if (!safe.unreadable.value) update(transform)
    }

    private val _notSaved = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** A change that couldn't be saved although the settings can be read: the app says so ([com.vknxworks.cordctrl.ui.components.NotSavedNotice]). */
    val notSaved: SharedFlow<Unit> = _notSaved

    /** Saves a change. If the phone's storage fails, the change is dropped instead of closing the app, and this is false. */
    suspend fun update(transform: (AppSettings) -> AppSettings): Boolean {
        return try {
            safe.edit { p ->
                val s = transform(p.toSettings())
                p[K.notifications] = s.notifications
                p[K.notificationText] = s.notificationText
                p[K.background] = s.background
                p[K.enterSends] = s.enterSends
                p[K.embeds] = s.embeds
                p[K.loadMedia] = s.loadMedia.key
                p[K.autoplayGifs] = s.autoplayGifs
                p[K.revealSpoilers] = s.revealSpoilers
                p[K.clock24h] = s.clock24h
                p[K.compact] = s.compact
                p[K.linuxTheme] = s.linuxTheme
                p[K.lockTimeout] = s.lockTimeout.name
                p[K.hideScreenshots] = s.hideScreenshots
                p[K.hideRecents] = s.hideRecents
                p[K.userAgent] = s.userAgent
                p[K.buildNumber] = s.buildNumber
                p[K.buildChecked] = s.buildChecked
                p[K.lastTab] = s.lastTab
            }
            true
        } catch (e: IOException) {
            if (!safe.unreadable.value) _notSaved.tryEmit(Unit)
            // The settings stay as they were.
            false
        }
    }
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
