package com.vknxworks.cordctrl

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.webkit.WebSettings
import android.widget.Toast
import com.vknxworks.cordctrl.data.Account
import com.vknxworks.cordctrl.data.Images
import com.vknxworks.cordctrl.data.Session
import com.vknxworks.cordctrl.data.crypto.DataKeyStore
import com.vknxworks.cordctrl.data.crypto.KeystoreWrapper
import com.vknxworks.cordctrl.data.discord.BuildNumber
import com.vknxworks.cordctrl.data.discord.Captcha
import com.vknxworks.cordctrl.data.discord.ClientInfo
import com.vknxworks.cordctrl.data.discord.EmojiTable
import com.vknxworks.cordctrl.data.discord.Endpoints
import com.vknxworks.cordctrl.data.discord.Rest
import com.vknxworks.cordctrl.data.lock.LockVault
import com.vknxworks.cordctrl.data.settings.AppSettings
import com.vknxworks.cordctrl.data.settings.SettingsRepository
import com.vknxworks.cordctrl.notify.BackgroundService
import com.vknxworks.cordctrl.notify.Notifier
import com.vknxworks.cordctrl.ui.lock.AppLock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /** Work that outlives a screen. A failure there must never close the app, so it's dropped here instead. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })
    val mainHandler = Handler(Looper.getMainLooper())

    val settings = SettingsRepository(context, appScope)

    /** The key the Discord sign-in is sealed with at rest. */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("cordctrl_data_at_rest"))
    val account = Account(context.filesDir, dataKeys, appScope, { toast(context.getString(R.string.not_saved)) })

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "cordctrl")

    /** One HTTP client for everything (its connections and threads are shared). */
    val http: OkHttpClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

    val images = Images(context, { http }, { userAgent() })
    val notifier = Notifier(context, this)
    val emoji: EmojiTable by lazy { context.assets.open("emoji.tsv").use { EmojiTable.load(it) } }

    /** Where Discord is: Discord itself, or (debug builds only) a local test stand-in. */
    @Volatile
    var endpoints: Endpoints = Endpoints()
        private set

    /** The signed-in session, or null. */
    val session = MutableStateFlow<Session?>(null)

    /** A CAPTCHA waiting for you to solve it (shown by the main screen). */
    val captcha = MutableStateFlow<Pair<Captcha, CompletableDeferred<String?>>?>(null)

    /** Short messages for you (toasts). */
    fun toast(text: String) {
        mainHandler.post { Toast.makeText(context, text, Toast.LENGTH_LONG).show() }
    }

    /**
     * What CordCtrl presents itself as, readable at once: the session starts before the saved settings have been
     * read, and used to go out with another browser name and build number than the ones saved at sign-in.
     */
    private val client = context.getSharedPreferences("client", Context.MODE_PRIVATE)

    /**
     * The saved sign-in has been read. Opening it asks the phone's security chip, which takes up to a third of a second:
     * that starts with the process, off the main thread, while the screen is being built.
     */
    val accountRead: StateFlow<Boolean> get() = account.ready

    private var foreground = false
    private var pauseJob: Job? = null

    init {
        AppLock.onLocked = { vault.close() }
        // A saved sign-in that opens later than at the start (the phone's secure storage was busy): go on with it.
        appScope.launch {
            var shut = false
            account.unreadable.collect {
                if (it) shut = true
                else if (shut) {
                    shut = false
                    withContext(Dispatchers.Main) {
                        if (foreground) front()
                    }
                    applyBackground()
                }
            }
        }
        appScope.launch {
            settings.loaded.first { it }
            settings.settings.map { it.userAgent to it.buildNumber }.distinctUntilChanged().collect { (ua, build) ->
                // Not from settings that can't be read, and not after starting over with new ones: Discord keeps seeing the
                // same browser as at the sign-in.
                if (settings.safe.unreadable.value) return@collect
                accountRead.first { it }
                val kept = client.getString("sign_in_ua", null).orEmpty()
                if (ua.isEmpty() && kept.isNotEmpty() && account.signedIn) {
                    settings.update { s -> if (s.userAgent.isEmpty()) s.copy(userAgent = kept, buildNumber = maxOf(s.buildNumber, client.getInt("build", 0))) else s }
                    return@collect
                }
                client.edit().putString("sign_in_ua", ua).putInt("build", build).apply()
            }
        }
        // The network came back (or changed): check the Gateway connection at once instead of waiting for the next
        // heartbeat (Linux: GNetworkMonitor).
        runCatching {
            context.getSystemService(android.net.ConnectivityManager::class.java)?.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    mainHandler.post { session.value?.check() }
                }
            })
        }
        if (BuildConfig.DEBUG) {
            // Debug builds only: the local test stand-in of Discord (see MainActivity), remembered across starts.
            context.getSharedPreferences("debug", Context.MODE_PRIVATE).getString("mock", null)?.let { endpoints = Endpoints.local(it) }
        }
    }

    /** Debug builds only: talk to a local stand-in of Discord at [base] instead (never in release builds). */
    fun useTestEndpoint(base: String?) {
        if (!BuildConfig.DEBUG) return
        context.getSharedPreferences("debug", Context.MODE_PRIVATE).edit().putString("mock", base).apply()
        endpoints = if (base != null) Endpoints.local(base) else Endpoints()
    }

    /** The web view's own user agent (Discord sees it at sign-in; CordCtrl then presents the same). */
    fun userAgent(): String = client.getString("sign_in_ua", null)?.ifEmpty { null } ?: defaultUa

    /**
     * Asked of Android's WebView once per WebView version, and kept: loading WebView held up every start by a good
     * part of a second.
     */
    private val defaultUa: String by lazy {
        val version = runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.longVersionCode}" } }.getOrNull().orEmpty()
        client.getString("default_ua", null)?.takeIf { it.isNotEmpty() && version.isNotEmpty() && client.getString("default_ua_for", null) == version }
            ?: runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull()?.also { client.edit().putString("default_ua", it).putString("default_ua_for", version).apply() }
            ?: ClientInfo.FALLBACK_UA
    }

    /** Discord's locale code for the phone's language. */
    fun locale(): String {
        val l = Locale.getDefault()
        return when (l.language) {
            "nl" -> "nl"
            "fr" -> "fr"
            "de" -> "de"
            "en" -> if (l.country == "GB") "en-GB" else "en-US"
            else -> "en-US"
        }
    }

    private fun clientInfo() = ClientInfo(userAgent(), locale(), client.getInt("build", 0).takeIf { it > 0 } ?: ClientInfo.FALLBACK_BUILD)

    /** A REST client without a token (QR sign-in). */
    fun anonymousRest() = Rest(endpoints, clientInfo(), "", locale(), ZoneId.systemDefault().id, http)

    /** Starts the session when signed in and none runs yet (main thread). */
    fun ensureSession(): Session? {
        session.value?.let { return it }
        val token = account.token() ?: return null
        val s = Session(this, token, clientInfo(), locale(), ZoneId.systemDefault().id)
        session.value = s
        if (!foreground && !keepsRunning()) s.pause()
        appScope.launch { images.trimDisk() }
        return s
    }

    /** After a sign-in: keep the token, connect, show the tabs. */
    fun signedIn(token: String, userAgent: String?): Boolean {
        if (!account.save(token)) return false
        if (userAgent != null) client.edit().putString("sign_in_ua", userAgent).apply()
        if (userAgent != null) appScope.launch { settings.remember { it.copy(userAgent = userAgent) } }
        session.value?.stop()
        session.value = null
        ensureSession()
        applyBackground()
        return true
    }

    /** Discord said the token isn't valid any more. */
    fun onSignedOutByDiscord() {
        session.value = null
        notifier.withdrawAll()
        appScope.launch {
            forgetSignIn()
            applyBackground()
        }
        toast(context.getString(R.string.signed_out_by_discord))
    }

    /** The sign-in goes from this phone; when that doesn't work it comes back at the next start, so that is said. */
    private suspend fun forgetSignIn() {
        if (!account.forget()) toast(context.getString(R.string.sign_in_not_deleted))
    }

    /** Signs out: everything about the account goes from this phone, then Discord revokes the token. False: still signed in, nothing changed. */
    suspend fun signOut(): Boolean {
        withContext(Dispatchers.Main) {
            // On the phone first: when that doesn't work nothing has changed, and the session isn't ended behind your back.
            if (!account.forget()) {
                toast(context.getString(R.string.sign_in_not_deleted))
                return@withContext false
            }
            val old = session.value
            session.value = null
            notifier.withdrawAll()
            // Without an answer you're still signed out here.
            old?.signOut()
            true
        }.let { if (!it) return false }
        withContext(Dispatchers.IO) { images.clear() }
        client.edit().remove("sign_in_ua").apply()
        settings.remember { it.copy(userAgent = "") }
        applyBackground()
        return true
    }

    /**
     * The key behind the PIN can't be used any more and the fingerprint doesn't open the lock either. Unlike "Forgot
     * PIN?" everything stays: nothing is encrypted with that key. The old lock stays until [pin] is saved, so cut off
     * before that, this can be done again.
     */
    suspend fun replaceLostLock(pin: String): Unit = withContext(Dispatchers.Default) { vault.setUp(pin) }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so the lock goes, you're
     * signed out of Discord on this phone and its cached pictures are deleted (as CordCtrl for Linux does).
     */
    suspend fun forgetEverything() = withContext(NonCancellable) {
        // To the end, also when the lock screen goes meanwhile (the app is closed): the lock may only go once the
        // account behind it is gone, whatever fails in signing out.
        // [Account.forget] once more: what fails after the deletion doesn't keep the lock on.
        val gone = runCatching { signOut() }.getOrElse { withContext(Dispatchers.Main) { account.forget() } }
        if (!gone) return@withContext
        withContext(Dispatchers.Main) {
            session.value?.stop()
            session.value = null
        }
        // The settings go too, also a damaged file that was set aside. The account is gone; the rest can be done again.
        if (runCatching { settings.safe.wipe(); vault.disable() }.isFailure) {
            toast(context.getString(R.string.lock_off_failed))
            return@withContext
        }
        AppLock.markUnlocked()
    }

    suspend fun enableLock(pin: String) {
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** After the PIN was confirmed. Nothing is sealed with the lock here. Throws, still on, when it can't or the app locked. */
    fun disableLock() = vault.turnOff()

    fun onUnlocked() {
        AppLock.markUnlocked()
    }

    /** Whether CordCtrl keeps its connection while you're away. */
    fun keepsRunning(s: AppSettings = settings.settings.value): Boolean =
        // Notifications are what the connection is kept for: with Android's notification permission refused, it isn't.
        s.background && s.notifications && account.signedIn && notifier.allowed()

    /** Starts or stops the background service to match the settings (after the saved settings are read). */
    fun applyBackground() {
        appScope.launch {
            settings.loaded.first { it }
            accountRead.first { it }
            val intent = Intent(context, BackgroundService::class.java)
            withContext(Dispatchers.Main) {
                if (keepsRunning()) {
                    runCatching { context.startForegroundService(intent) }
                    session.value?.resume()
                } else {
                    runCatching { context.stopService(intent) }
                    if (!foreground) session.value?.pause()
                }
            }
        }
    }

    /** CordCtrl came to the front (or left it). Without background mode the connection closes a minute after you leave. */
    fun onForeground(visible: Boolean) {
        foreground = visible
        pauseJob?.cancel()
        if (visible) {
            if (accountRead.value) front() else appScope.launch(Dispatchers.Main) {
                accountRead.first { it }
                if (foreground) front()
            }
            return
        }
        session.value?.windowState(false)
        if (!keepsRunning()) pauseJob = appScope.launch(Dispatchers.Main) {
            delay(60_000)
            if (!foreground && !keepsRunning()) session.value?.pause()
        }
    }

    private fun front() {
        ensureSession()?.let {
            it.resume()
            it.check()
            it.windowState(true)
        }
    }

    /** Shows the CAPTCHA to you; the answer, or null when it can't be shown (CordCtrl isn't on screen) or was closed. */
    suspend fun solveCaptcha(c: Captcha): String? {
        if (!foreground) return null
        val d = CompletableDeferred<String?>()
        captcha.value = c to d
        return try {
            d.await()
        } finally {
            if (captcha.value?.second === d) captcha.value = null
        }
    }

    /** Learns the web client's current build number the way a browser gets it (the app page and its scripts). */
    suspend fun discoverBuildNumber(rest: Rest): Int? = withContext(Dispatchers.IO) {
        fun get(url: String): String? = runCatching {
            http.newCall(Request.Builder().url(url).header("User-Agent", rest.info.userAgent).header("Accept-Language", "en-US,en;q=0.9").build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
        }.getOrNull()
        val web = rest.ep.web
        val html = get("$web/app") ?: return@withContext null
        BuildNumber.findIn(html)?.let { return@withContext it }
        // The build number usually sits in one of the last scripts.
        for (src in BuildNumber.scriptsIn(html).reversed().take(12)) {
            val js = get(if (src.startsWith("http")) src else "$web$src") ?: continue
            BuildNumber.findIn(js)?.let { return@withContext it }
        }
        null
    }
}

val Context.container: AppContainer
    get() = (applicationContext as CordCtrlApp).container
