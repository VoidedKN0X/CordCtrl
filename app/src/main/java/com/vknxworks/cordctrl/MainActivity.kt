package com.vknxworks.cordctrl

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.vknxworks.cordctrl.ui.discordTarget
import com.vknxworks.cordctrl.ui.components.NotSavedNotice
import com.vknxworks.cordctrl.ui.components.SettingsNotice
import com.vknxworks.cordctrl.ui.lock.AppLock
import com.vknxworks.cordctrl.ui.lock.AppLockGate
import com.vknxworks.cordctrl.ui.lock.GuardWindow
import com.vknxworks.cordctrl.ui.lock.lockCovering
import com.vknxworks.cordctrl.ui.nav.AppRoot
import com.vknxworks.cordctrl.ui.nav.OpenRequests
import com.vknxworks.cordctrl.ui.theme.CordCtrlTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val KEY_HANDLED = "handled_intents"

class MainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
        // The lock's time-away check (side trips such as a file picker end here).
        val c = container
        AppLock.onMainScreenShown(c.vault.enabled, c.settings.settings.value.lockTimeout.millis)
        // The notification permission may have changed in Android's settings: the background connection follows it.
        c.applyBackground()
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        container.applyBackground()
    }

    /**
     * The intents already taken, kept across process death: Android brings back a task whose process was killed
     * with the intent that reopened it (a notification, a discord:// link) as the activity's own, so it must open,
     * while an intent already taken, handed back again after a restart, must not open twice.
     */
    private var handled: List<String> = emptyList()

    /** The saved sign-in has been read, and the session runs if there is one. */
    private var accountReady by mutableStateOf(false)

    private fun intentKey(i: Intent): String = listOf(i.action, i.dataString, i.getStringExtra(EXTRA_TARGET)).joinToString("|")

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(KEY_HANDLED, ArrayList(handled))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /** What a notification, launcher shortcut, discord:// link (or, in debug builds, a test) asked to open. */
    private fun take(intent: Intent?) {
        intent ?: return
        handled = (handled - intentKey(intent) + intentKey(intent)).takeLast(10)
        val target = when (intent.action) {
            ACTION_OPEN -> intent.getStringExtra(EXTRA_TARGET)
            Intent.ACTION_VIEW -> intent.data?.toString()?.takeIf { it.startsWith("discord:") }?.let { discordTarget(it) }
            else -> null
        }
        if (BuildConfig.DEBUG) debugHooks(intent)
        // Once only, also after the activity is recreated.
        intent.action = null
        if (target != null) OpenRequests.pending.value = target
    }

    /**
     * Debug builds only (never in a release: BuildConfig.DEBUG is false there and this goes): talk to a local stand-in
     * of Discord for testing without an account, `--es mock http://127.0.0.1:<port> --es token <its test token>`.
     */
    private fun debugHooks(intent: Intent) {
        val mock = intent.getStringExtra("mock")
        if (mock != null) {
            val c = container
            c.useTestEndpoint(mock.takeIf { it.isNotEmpty() })
            intent.getStringExtra("token")?.let { c.signedIn(it, null) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = container
        handled = savedInstanceState?.getStringArrayList(KEY_HANDLED).orEmpty()
        if (savedInstanceState == null || intent.action != null && intentKey(intent) !in handled) take(intent)
        // The saved sign-in is still being read at a cold start: the pages (which differ signed in and out) wait for it.
        if (c.accountRead.value) {
            c.ensureSession()
            accountReady = true
        } else lifecycleScope.launch {
            c.accountRead.first { it }
            c.ensureSession()
            accountReady = true
        }
        enableEdgeToEdge()
        // Hidden from screenshots until the saved settings say otherwise, and no frame drawn before they're in.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val firstFrame = FirstFrameGate(this)
        setContent {
            val dark = isSystemInDarkTheme()
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose { }
            }
            val loaded by c.settings.loaded.collectAsStateWithLifecycle()
            val settings by c.settings.settings.collectAsStateWithLifecycle()
            val session by c.session.collectAsStateWithLifecycle()
            SideEffect { if (loaded && accountReady) firstFrame.ready = true }
            // "Hide in screenshots": FLAG_SECURE. Always on while the lock screen or a PIN screen shows.
            val secure = !loaded || settings.hideScreenshots || lockCovering(c.vault) || com.vknxworks.cordctrl.ui.lock.SecretScreens.showing > 0
            // "Hide in recent apps": a blank Recents card. Always with the app lock on.
            val blankRecents = settings.hideRecents || c.vault.enabled
            GuardWindow(lockCovering(c.vault), sensitive = true)
            LaunchedEffect(secure, blankRecents) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                setRecentsScreenshotEnabled(!blankRecents)
            }
            // Notifications are asked for once you're signed in (they're what the background connection is for).
            // Asked once by itself: refused, it's asked again only from Settings > Notifications (no prompt at every start).
            LaunchedEffect(session != null, settings.notifications) {
                val prefs = getSharedPreferences("ui", MODE_PRIVATE)
                if (session != null && settings.notifications && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                    !prefs.getBoolean("asked_notifications", false)
                ) {
                    prefs.edit().putBoolean("asked_notifications", true).apply()
                    AppLock.expectReturn()
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                }
            }
            CordCtrlTheme(dark) {
                AppLockGate {
                    if (accountReady) AppRoot()
                    SettingsNotice(c.settings.safe)
                    NotSavedNotice(c.settings.notSaved)
                }
            }
        }
    }

    companion object {
        const val ACTION_OPEN = "com.vknxworks.cordctrl.OPEN"
        const val EXTRA_TARGET = "target"
    }
}

/**
 * Holds back the window's first frame until the saved settings have been applied, so the app doesn't flash its
 * default settings first. After [MAX_WAIT_MS] the frame is drawn regardless.
 */
internal class FirstFrameGate(activity: ComponentActivity) {
    @Volatile
    var ready = false

    init {
        val content: View = activity.findViewById(android.R.id.content)
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready && SystemClock.uptimeMillis() - started < MAX_WAIT_MS) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    private companion object {
        const val MAX_WAIT_MS = 500L
    }
}
