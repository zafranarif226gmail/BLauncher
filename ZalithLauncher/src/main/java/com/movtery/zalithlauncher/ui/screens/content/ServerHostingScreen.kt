package com.movtery.zalithlauncher.ui.screens.content

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.ServerHost
import com.movtery.zalithlauncher.ui.components.ServerHostingPolicy
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.utils.network.ConnectivityStatus
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel

/** Live provider pages inside the APK; never clones their backend or intercepts sign-in. */
@Composable
fun ServerHostingScreen(
    key: NormalNavKey.ServerHosting,
    backStackViewModel: ScreenBackStackViewModel,
    eventViewModel: EventViewModel
) {
    BaseScreen(screenKey = key, currentKey = backStackViewModel.mainScreen.currentKey) { visible ->
        val provider = ServerHost.entries.firstOrNull { it.name == key.provider }
        if (provider == null) {
            Text(stringResource(R.string.servers_web_unavailable), Modifier.padding(16.dp))
        } else {
            HostingWebPanel(provider, visible) { url ->
                // Only explicit browser fallback or off-provider navigation uses this confirmation.
                eventViewModel.sendEvent(EventViewModel.Event.OpenLink(url))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HostingWebPanel(provider: ServerHost, visible: Boolean, openExternal: (String) -> Unit) {
    val context = LocalContext.current
    val online by ConnectivityStatus.online.collectAsStateWithLifecycle()
    var loading by remember(provider) { mutableStateOf(false) }
    var failed by remember(provider) { mutableStateOf(false) }
    var blocked by remember(provider) { mutableStateOf(false) }
    var canGoBack by remember(provider) { mutableStateOf(false) }
    var origin by remember(provider) { mutableStateOf(ServerHostingPolicy.originLabel(provider.url)) }
    var loaded by remember(provider) { mutableStateOf(false) }
    var showMenu by remember(provider) { mutableStateOf(false) }
    var showHelp by remember(provider) { mutableStateOf(false) }
    // A missing/disabled Android System WebView must produce an explanation, not a button crash.
    val webView = remember(context, provider) {
        runCatching { WebView(context) }.getOrNull()
    }

    fun navigate(view: WebView?, url: String): Boolean = when (ServerHostingPolicy.navigation(provider, url)) {
        ServerHostingPolicy.Navigation.EMBEDDED -> false
        ServerHostingPolicy.Navigation.EXTERNAL -> {
            // Google/other external authentication is not disguised as an embedded browser.
            // No OAuth keys, UA spoofing, token interception or automatic external launch.
            view?.stopLoading()
            loading = false
            openExternal(url)
            true
        }
        ServerHostingPolicy.Navigation.BLOCKED -> {
            blocked = true
            loading = false
            true
        }
    }

    DisposableEffect(webView) {
        webView?.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.safeBrowsingEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.setGeolocationEnabled(false)
            settings.mediaPlaybackRequiresUserGesture = true
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            // Platform WebView handles provider session cookies. No native password/token capture.
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return true
                    // Subframes must not trigger native dialogs for ads or hidden auth redirects.
                    if (!request.isForMainFrame) {
                        return ServerHostingPolicy.navigation(provider, url) != ServerHostingPolicy.Navigation.EMBEDDED
                    }
                    return navigate(view, url)
                }

                @Deprecated("Required for older WebView implementations")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
                    url?.let { navigate(view, it) } ?: true

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    // Defense in depth: Android does not call shouldOverrideUrlLoading for
                    // every POST/programmatic navigation. Never display an off-provider page.
                    if (ServerHostingPolicy.navigation(provider, url.orEmpty()) != ServerHostingPolicy.Navigation.EMBEDDED) {
                        view?.stopLoading()
                        loading = false
                        blocked = true
                        return
                    }
                    loading = true
                    failed = false
                    blocked = false
                    origin = ServerHostingPolicy.originLabel(url.orEmpty())
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    loading = false
                    canGoBack = view?.canGoBack() == true
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    canGoBack = view?.canGoBack() == true
                    origin = ServerHostingPolicy.originLabel(url.orEmpty())
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    if (request?.isForMainFrame == true) { failed = true; loading = false }
                }

                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
                    if (request?.isForMainFrame == true) { failed = true; loading = false }
                }

                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                    handler?.cancel() // NEVER continue past a TLS/certificate error.
                    failed = true
                    loading = false
                }
            }
        }
        onDispose {
            webView?.apply {
                stopLoading()
                webViewClient = WebViewClient()
                webChromeClient = null
                // Keep provider sessions; never delete global WebView data or other accounts.
                CookieManager.getInstance().flush()
                removeAllViews()
                destroy()
            }
        }
    }

    LaunchedEffect(webView, online, visible) {
        if (webView != null) {
            if (visible && online && !loaded) {
                loaded = true
                webView.loadUrl(provider.url)
            } else if (!visible || !online) {
                webView.stopLoading()
                loading = false
            }
            if (visible) webView.onResume() else webView.onPause()
        }
    }
    BackHandler(enabled = visible && canGoBack) { webView?.goBack() }

    Column(Modifier.fillMaxSize()) {
        // One compact toolbar: the live dashboard gets all remaining space immediately.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(provider.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(origin, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            IconButton(enabled = online && webView != null, onClick = {
                failed = false
                blocked = false
                loading = true
                webView?.loadUrl(provider.url)
            }) {
                Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.servers_reload))
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.servers_more))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.generic_back)) },
                        enabled = canGoBack,
                        onClick = { showMenu = false; webView?.goBack() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.servers_browser_fallback)) },
                        enabled = online,
                        onClick = { showMenu = false; openExternal(provider.url) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.servers_help)) },
                        onClick = { showMenu = false; showHelp = true }
                    )
                }
            }
        }
        // Only actual connection/security errors occupy page space; no persistent warning.
        if (!online) Text(stringResource(R.string.servers_offline), Modifier.padding(12.dp))
        if (webView == null) Text(stringResource(R.string.servers_web_unavailable), Modifier.padding(12.dp))
        if (failed) Text(stringResource(R.string.servers_web_error), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
        if (blocked) Text(stringResource(R.string.servers_navigation_blocked), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (webView != null) AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { webView }
        )
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.servers_help)) },
            text = { Text(stringResource(R.string.servers_signin_notice)) },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.generic_close)) }
            }
        )
    }
}
