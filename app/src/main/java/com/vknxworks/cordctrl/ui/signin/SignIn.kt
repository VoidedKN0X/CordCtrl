package com.vknxworks.cordctrl.ui.signin

import com.vknxworks.cordctrl.ui.components.keyboardOnItsSide
import androidx.compose.foundation.layout.imePadding
import android.annotation.SuppressLint
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.cordctrl.R
import com.vknxworks.cordctrl.container
import com.vknxworks.cordctrl.data.discord.Captcha
import com.vknxworks.cordctrl.data.discord.QrCode
import com.vknxworks.cordctrl.data.discord.RemoteAuth
import com.vknxworks.cordctrl.data.discord.User
import com.vknxworks.cordctrl.ui.UserAvatar
import com.vknxworks.cordctrl.ui.common.AccountUnreadable
import com.vknxworks.cordctrl.ui.components.CtrlButton
import com.vknxworks.cordctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.cordctrl.ui.components.Group
import com.vknxworks.cordctrl.ui.components.GroupRow
import com.vknxworks.cordctrl.ui.components.LoadingView
import com.vknxworks.cordctrl.ui.components.PillButton
import com.vknxworks.cordctrl.ui.components.ScreenTopBar
import com.vknxworks.cordctrl.ui.lock.GuardWindow
import com.vknxworks.cordctrl.ui.nav.LocalNavigator
import com.vknxworks.cordctrl.ui.nav.QrSignInRoute
import com.vknxworks.cordctrl.ui.nav.SettingsRoute
import com.vknxworks.cordctrl.ui.nav.WebSignInRoute
import com.vknxworks.cordctrl.ui.openUrl
import com.vknxworks.cordctrl.ui.theme.CtrlColors
import com.vknxworks.cordctrl.ui.theme.Gutter
import com.vknxworks.cordctrl.ui.theme.LocalCtrlColors
import com.vknxworks.cordctrl.ui.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The first screen without an account: sign in on Discord's own page, or with a QR code. */
@Composable
fun WelcomeScreen() {
    val nav = LocalNavigator.current
    val shut by LocalContext.current.container.account.unreadable.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(top = 48.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Logo(64.dp)
        Spacer(Modifier.size(16.dp))
        Text("CordCtrl", style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.welcome_sub), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        Spacer(Modifier.size(24.dp))
        if (shut) AccountUnreadable()
        else {
            CtrlButton(stringResource(R.string.sign_in_discord), { nav.navigate(WebSignInRoute) }, Modifier.fillMaxWidth().padding(horizontal = Gutter), icon = Icons.Outlined.Language)
            Spacer(Modifier.size(10.dp))
            CtrlSecondaryButton({ nav.navigate(QrSignInRoute) }, Modifier.fillMaxWidth().padding(horizontal = Gutter)) {
                androidx.compose.material3.Icon(Icons.Outlined.QrCode2, null, Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sign_in_qr))
            }
        }
        Spacer(Modifier.size(12.dp))
        Group(footer = stringResource(R.string.welcome_footer)) {
            GroupRow(stringResource(R.string.settings), icon = Icons.Outlined.Tune, showChevron = true, onClick = { nav.navigate(SettingsRoute) })
        }
    }
}

/** CordCtrl's chat bubble with two eyes. */
@Composable
fun Logo(size: androidx.compose.ui.unit.Dp) {
    val ink = CtrlColors.Background
    val fill = CtrlColors.Accent
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val path = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(w * 0.08f, w * 0.14f, w * 0.92f, w * 0.72f, w * 0.2f, w * 0.2f))
            moveTo(w * 0.25f, w * 0.66f)
            lineTo(w * 0.46f, w * 0.69f)
            lineTo(w * 0.22f, w * 0.9f)
            close()
        }
        drawPath(path, fill)
        drawOval(ink, Offset(w * 0.28f, w * 0.34f), Size(w * 0.13f, w * 0.16f))
        drawOval(ink, Offset(w * 0.59f, w * 0.34f), Size(w * 0.13f, w * 0.16f))
    }
}

/** Reads the token Discord's web app keeps (in its localStorage, through a fresh frame, since the app hides its own). */
private const val READ_TOKEN = "(function(){try{var f=document.createElement('iframe');f.style.display='none';document.body.appendChild(f);var v=f.contentWindow.localStorage.getItem('token');f.remove();if(!v)return '';try{return JSON.parse(v)}catch(e){return v}}catch(e){return ''}})()"

/** Nothing of the sign-in page stays on the phone: cookies and storage go before and after. */
private fun wipeWebData() {
    runCatching { CookieManager.getInstance().removeAllCookies(null) }
    runCatching { CookieManager.getInstance().flush() }
    runCatching { WebStorage.getInstance().deleteAllData() }
}

/**
 * Discord's login page in a web view (Android's WebView, its own user agent): you type your e-mail and password there,
 * and Discord handles CAPTCHAs, two-factor codes and new-location checks itself. Once it opens the app, CordCtrl
 * reads the token the page keeps, closes the view and wipes what the page stored. CordCtrl never sees your password.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebSignInScreen() {
    com.vknxworks.cordctrl.ui.lock.SecretScreen()
    val ctx = LocalContext.current
    val texts = LocalResources.current
    val c = ctx.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(texts.getString(R.string.loading_signin)) }
    var done by remember { mutableStateOf(false) }
    var trying by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<WebView?>(null) }
    GuardWindow(true)
    DisposableEffect(Unit) {
        wipeWebData()
        onDispose {
            view?.destroy()
            wipeWebData()
        }
    }
    fun finish(token: String, ua: String) {
        if (done) return
        done = true
        if (c.signedIn(token, ua)) ctx.toast(R.string.signed_in) else {
            done = false
            ctx.toast(R.string.couldnt_keep_signin)
        }
    }
    fun tryToken(v: WebView) {
        if (done || trying) return
        trying = true
        // The page may store the token a moment after it opens the app: try for 20 seconds.
        scope.launch {
            var tries = 0
            while (isActive && !done && tries++ < 30) {
                v.evaluateJavascript(READ_TOKEN) { raw ->
                    val token = runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
                    if (token.length > 20 && !token.contains(' ')) finish(token, v.settings.userAgentString)
                }
                delay(700)
            }
            trying = false
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        if (keyboardOnItsSide()) Spacer(Modifier.statusBarsPadding()) else ScreenTopBar(stringResource(R.string.sign_in_discord))
        if (!keyboardOnItsSide()) Text(status, style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter, vertical = 4.dp))
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setSupportMultipleWindows(true)
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun doUpdateVisitedHistory(v: WebView, url: String?, isReload: Boolean) {
                            val u = url?.let { Uri.parse(it) }
                            status = u?.host.orEmpty()
                            val path = u?.path.orEmpty()
                            if (path.startsWith("/channels") || path.startsWith("/app")) tryToken(v)
                        }

                        override fun onPageFinished(v: WebView, url: String?) {
                            status = url?.let { Uri.parse(it).host }.orEmpty()
                        }

                        override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) status = error.description?.toString().orEmpty()
                        }

                        override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                            val u = request.url
                            // Only Discord's own pages load here; anything else (help, terms) goes to the browser.
                            val host = u.host.orEmpty()
                            val discord = host == "discord.com" || host.endsWith(".discord.com") || host.endsWith("hcaptcha.com") || host == Uri.parse(c.endpoints.web).host
                            if (!discord && (u.scheme == "http" || u.scheme == "https")) {
                                openUrl(context, u.toString())
                                return true
                            }
                            return u.scheme != "http" && u.scheme != "https"
                        }
                    }
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        // Links Discord's page opens in new windows (terms, help) go to the browser.
                        override fun onCreateWindow(v: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                            val tmp = WebView(context)
                            tmp.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(w: WebView, request: WebResourceRequest): Boolean {
                                    openUrl(context, request.url.toString())
                                    w.destroy()
                                    return true
                                }
                            }
                            (resultMsg.obj as WebView.WebViewTransport).webView = tmp
                            resultMsg.sendToTarget()
                            return true
                        }
                    }
                    view = this
                    loadUrl("${c.endpoints.web}/login")
                }
            },
            modifier = Modifier.fillMaxWidth().weight(1f).navigationBarsPadding(),
        )
    }
}

/** Draws a QR code (black on white, with the quiet zone). */
@Composable
private fun QrImage(text: String) {
    val code = remember(text) { runCatching { QrCode.encodeText(text) }.getOrNull() }
    Canvas(Modifier.size(264.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)) {
        val q = code ?: return@Canvas
        val n = q.size
        val quiet = 3
        val cell = kotlin.math.floor(size.minDimension / (n + 2 * quiet))
        val ox = (size.width - cell * n) / 2
        val oy = (size.height - cell * n) / 2
        for (y in 0 until n) for (x in 0 until n) if (q.get(x, y)) drawRect(Color.Black, Offset(ox + x * cell, oy + y * cell), Size(cell, cell))
    }
}

/** QR sign-in: scan the code with the Discord app on another phone and confirm there (Discord's remote auth). */
@Composable
fun QrSignInScreen() {
    com.vknxworks.cordctrl.ui.lock.SecretScreen()
    val ctx = LocalContext.current
    val c = ctx.container
    var step by remember { mutableStateOf<RemoteAuth.Step?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        step = null
        val ch = RemoteAuth.start(c.anonymousRest(), this)
        for (s in ch) {
            step = s
            if (s is RemoteAuth.Step.Token) {
                if (c.signedIn(s.token, null)) ctx.toast(R.string.signed_in) else ctx.toast(R.string.couldnt_keep_signin)
                break
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.sign_in_qr))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Gutter, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.qr_how), style = MaterialTheme.typography.bodyMedium)
            when (val s = step) {
                null -> {
                    LoadingView()
                    Text(stringResource(R.string.making_code), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                }
                is RemoteAuth.Step.Qr -> {
                    QrImage(s.url)
                    Text(stringResource(R.string.code_two_minutes), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                }
                is RemoteAuth.Step.Scanned -> {
                    UserAvatar(User(id = s.id.toLongOrNull() ?: 0, username = s.username, avatar = s.avatar), 80.dp)
                    Text(s.username, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.confirm_other_phone), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                }
                is RemoteAuth.Step.Token -> LoadingView()
                RemoteAuth.Step.Cancelled, is RemoteAuth.Step.Failed -> {
                    Text(
                        if (s is RemoteAuth.Step.Failed) stringResource(R.string.code_stopped, s.why) else stringResource(R.string.qr_cancelled),
                        style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, textAlign = TextAlign.Center,
                    )
                    PillButton(stringResource(R.string.new_code), { attempt++ })
                }
            }
        }
    }
}

/** A CAPTCHA Discord asks for: Discord's hCaptcha in a web view, solved by you; the answer goes back with the request. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CaptchaDialog(c: Captcha, onAnswer: (String?) -> Unit) {
    val ctx = LocalContext.current
    val container = ctx.container
    if (c.service != "hcaptcha" || c.sitekey.isEmpty()) {
        LaunchedEffect(c) {
            ctx.toast(R.string.captcha_unsupported)
            onAnswer(null)
        }
        return
    }
    val dark = LocalCtrlColors.current.isDark
    val html = remember(c, dark) {
        val sitekey = JSONObject.quote(c.sitekey)
        val rqdata = JSONObject.quote(c.rqdata.orEmpty())
        """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1">
<style>body{margin:0;display:flex;align-items:center;justify-content:center;min-height:100vh;background:${if (dark) "#111215" else "#F3F4F7"}}</style>
<script>
function go(){
  var id = hcaptcha.render('box', { sitekey: $sitekey, theme: '${if (dark) "dark" else "light"}', callback: function(t){ cord.post(t); } });
  var rq = $rqdata;
  if (rq) { hcaptcha.setData(id, { rqdata: rq }); }
}
</script>
<script src="https://js.hcaptcha.com/1/api.js?render=explicit&onload=go" async defer></script>
</head><body><div id="box"></div></body></html>"""
    }
    // The same page goes on when the phone is turned.
    val web = remember(html) {
        movableContentOf {
            AndroidView(factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun post(token: String) {
                            post { onAnswer(token) }
                        }
                    }, "cord")
                    loadDataWithBaseURL("${container.endpoints.web}/", html, "text/html", "utf-8", null)
                }
            }, onRelease = { it.destroy() }, modifier = Modifier.fillMaxSize())
        }
    }
    val low = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < 480.dp
    Dialog(onDismissRequest = { onAnswer(null) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val frame = Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(26.dp)).background(CtrlColors.Surface).padding(16.dp)
        val words: @Composable () -> Unit = {
            Text(stringResource(R.string.are_you_human), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.captcha_why), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
        }
        val cancel: @Composable (Modifier) -> Unit = {
            TextButton(onClick = { onAnswer(null) }, modifier = it) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) }
        }
        if (low) {
            // Beside each other on a phone on its side: one below the other, "Cancel" was out of reach.
            Row(frame, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { words() }
                    cancel(Modifier.align(Alignment.End))
                }
                Box(Modifier.weight(1.5f).fillMaxHeight()) { web() }
            }
        } else {
            Column(frame) {
                words()
                Spacer(Modifier.size(8.dp))
                Box(Modifier.fillMaxWidth().weight(1f, fill = false).height(520.dp)) { web() }
                cancel(Modifier.align(Alignment.End))
            }
        }
    }
}
