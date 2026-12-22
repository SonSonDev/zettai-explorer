package com.sonson.zettaiexplorer.ui.html

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.WebViewAssetLoader
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.html.FolderPathHandler
import com.sonson.zettaiexplorer.data.markdown.MarkdownPathHandler
import com.sonson.zettaiexplorer.data.markdown.isMarkdownName
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.shortcut.pinTargetOf
import com.sonson.zettaiexplorer.ui.shortcut.pinToHomeScreen
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.File

private const val AssetHost = "appassets.androidplatform.net"
private const val PagePrefix = "/page/"
private const val RawPrefix = "/raw/"

/**
 * An HTML file shown in a `WebView`: a plain page, or an artifact exported from Claude. The bar has the name, Back, and a globe that lets the
 * page use the network (off by default, the choice is the Settings page's); Back first goes back in the pages the user followed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HtmlViewerScreen(
    path: String,
    viewModel: HtmlViewerViewModel,
    onBack: () -> Unit,
    /** Whether the page is in the vault: it is then never pinned to the home screen. */
    inVault: Boolean = false,
) {
    val allowed by viewModel.allowNetwork.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = context.resources
    val pinTarget = remember(path, inVault) { pinTargetOf(path, if (isMarkdownName(path)) FileType.Markdown else FileType.Html, inVault) }
    var painted by remember(path) { mutableStateOf(false) }
    var webView by remember(path) { mutableStateOf<WebView?>(null) }
    // A Markdown file is rendered by the app (see MarkdownPathHandler); a button switches to its plain text.
    val markdown = remember(path) { isMarkdownName(path) }
    var raw by rememberSaveable(path) { mutableStateOf(false) }
    // The WebView goes back through the pages the user followed before the screen closes.
    BackHandler { webView?.takeIf { it.canGoBack() }?.goBack() ?: onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(File(path).name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    if (pinTarget != null) {
                        IconButton(
                            onClick = {
                                if (!pinToHomeScreen(context, pinTarget)) scope.launch { snackbar.showSnackbar(resources.getString(R.string.pin_unsupported)) }
                            },
                        ) { Icon(Glyphs.Home, contentDescription = stringResource(R.string.action_pin_home)) }
                    }
                    if (markdown) {
                        IconButton(onClick = { raw = !raw; painted = false }) {
                            Icon(
                                if (raw) Glyphs.File else Glyphs.Html,
                                contentDescription = stringResource(if (raw) R.string.markdown_show_rendered else R.string.markdown_show_source),
                            )
                        }
                    }
                    val on = allowed == true
                    IconButton(
                        onClick = {
                            viewModel.setAllowNetwork(!on)
                            scope.launch {
                                snackbar.showSnackbar(resources.getString(if (on) R.string.html_network_blocked else R.string.html_network_allowed))
                            }
                        },
                        enabled = allowed != null,
                    ) {
                        Icon(
                            Glyphs.Network,
                            contentDescription = stringResource(if (on) R.string.html_network_turn_off else R.string.html_network_turn_on),
                            tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // Nothing is loaded until the choice about the network is known.
            allowed?.let { network ->
                PageWebView(
                    file = File(path),
                    allowNetwork = network,
                    markdown = markdown,
                    raw = raw,
                    onFirstPaint = { painted = true },
                    onCreated = { webView = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // A page that waits for its fonts or scripts paints late: show that something is happening.
            if (!painted) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopStart))
        }
    }
}

/**
 * Renders the page. The HTML is untrusted: it is served from a virtual https address by [FolderPathHandler] (no `file://`, nothing outside its
 * folder), file and content access are off, no Java object is exposed to its scripts, and links leaving the page open in the browser. Whatever is
 * not ours (another host) is answered with a refusal unless [allowNetwork]; the WebView's own network block backs that up for what an
 * interception cannot see (a WebSocket, say).
 *
 * The WebView has explicit `MATCH_PARENT` layout params: by default it wraps its content, so a page's `height: 100%` and `100dvh` resolve to 0
 * and a `body` background is painted in an empty area (a white page with light text). It is built on a themed context so that
 * `prefers-color-scheme` follows the phone, and a change of theme or of the network choice rebuilds it.
 */
@SuppressLint("SetJavaScriptEnabled") // A page is interactive: scripts are the point.
@Composable
private fun PageWebView(
    file: File,
    allowNetwork: Boolean,
    markdown: Boolean,
    raw: Boolean,
    onFirstPaint: () -> Unit,
    onCreated: (WebView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val assetLoader = remember(file) {
        val folder = file.parentFile ?: file
        WebViewAssetLoader.Builder()
            .setDomain(AssetHost)
            .apply {
                if (markdown) {
                    addPathHandler(PagePrefix, MarkdownPathHandler(folder))
                    addPathHandler(RawPrefix, MarkdownPathHandler(folder, raw = true))
                } else {
                    addPathHandler(PagePrefix, FolderPathHandler(folder))
                }
            }
            .build()
    }
    val dark = isSystemInDarkTheme()
    val background = MaterialTheme.colorScheme.background.toArgb()
    // Bumped when the WebView's renderer process dies (memory pressure, a crash): the page is rebuilt, not the app.
    var attempt by remember(file) { mutableIntStateOf(0) }
    key(attempt, dark, allowNetwork, raw) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val themed = ContextThemeWrapper(ctx, if (dark) R.style.Theme_ZettaiExplorer_WebDark else R.style.Theme_ZettaiExplorer_WebLight)
                WebView(themed).apply {
                    // Behind a page that sets no background of its own.
                    setBackgroundColor(background)
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.apply {
                        // A Markdown page is text, never a program: its scripts (it has none of its own) stay off.
                        javaScriptEnabled = !markdown
                        domStorageEnabled = !markdown
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = !allowNetwork
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                            // An address of ours that no handler knows (outside "/page/") is a 404, never a trip to the network.
                            if (request.url.host == AssetHost) return assetLoader.shouldInterceptRequest(request.url) ?: missing()
                            return if (allowNetwork) null else blocked()
                        }

                        override fun onPageCommitVisible(view: WebView, url: String?) = onFirstPaint()

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (request.url.host == AssetHost) return false
                            openExternally(view.context, request.url)
                            return true
                        }

                        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                            attempt++
                            return true
                        }
                    }
                    onCreated(this)
                    loadUrl("https://$AssetHost${if (raw) RawPrefix else PagePrefix}${Uri.encode(file.name)}")
                }
            },
            onRelease = { it.destroy() },
        )
    }
}

private fun missing() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))

/** What a page that may not use the network gets for an address that is not ours: a refusal, quickly, instead of a wait. */
private fun blocked() = WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))

private fun openExternally(context: Context, uri: Uri) {
    if (uri.scheme !in setOf("http", "https", "mailto")) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No app can open this link: nothing to do.
    }
}
