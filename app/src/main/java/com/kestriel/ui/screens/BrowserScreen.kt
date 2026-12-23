package com.kestriel.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kestriel.KestrielApp
import com.kestriel.extract.ExtractChoice
import com.kestriel.extract.ExtractResult
import com.kestriel.extract.VideoSniffer
import com.kestriel.net.UrlSafety
import com.kestriel.ui.theme.spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as KestrielApp
    val scope = rememberCoroutineScope()

    var nextId by remember { mutableIntStateOf(1) }
    val tabs = remember {
        mutableStateListOf(BrowserTab(id = 0, title = "Home", url = "https://www.google.com"))
    }
    var activeIndex by remember { mutableIntStateOf(0) }
    var address by remember { mutableStateOf(tabs[0].url) }
    var status by remember { mutableStateOf("") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Pending media confirm (extractor or sniffer) before enqueue.
    var pendingMediaUrl by remember { mutableStateOf<String?>(null) }
    var pendingMediaName by remember { mutableStateOf("media.bin") }
    var pendingChoices by remember { mutableStateOf<List<ExtractChoice>>(emptyList()) }
    var extractLoading by remember { mutableStateOf(false) }

    val sniffer = remember { VideoSniffer() }
    val sniffed = remember { mutableStateListOf<String>() }

    val appSettings by app.container.settings.settings.collectAsState(
        initial = com.kestriel.data.settings.AppSettings(),
    )
    var showHistory by remember { mutableStateOf(false) }

    fun normalizeAddress(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return "about:blank"
        if (t.startsWith("http://", true) || t.startsWith("https://", true) || t == "about:blank") {
            return t
        }
        if (t.contains('.') && !t.contains(' ')) return "https://$t"
        return "https://www.google.com/search?q=${android.net.Uri.encode(t)}"
    }

    fun currentTab(): BrowserTab = tabs.getOrNull(activeIndex) ?: tabs[0]

    fun cookieHeaderFor(pageUrl: String): String? {
        return runCatching {
            CookieManager.getInstance().getCookie(pageUrl)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                FilterChip(
                    selected = index == activeIndex,
                    onClick = {
                        activeIndex = index
                        address = tab.url
                        webViewRef?.loadUrl(tab.url)
                    },
                    label = { Text(tab.title.take(18), maxLines = 1) },
                    trailingIcon = {
                        if (tabs.size > 1) {
                            IconButton(
                                onClick = {
                                    val closing = index == activeIndex
                                    tabs.removeAt(index)
                                    if (tabs.isEmpty()) {
                                        tabs.add(BrowserTab(id = nextId++, title = "Home", url = "https://www.google.com"))
                                        activeIndex = 0
                                    } else if (closing) {
                                        activeIndex = index.coerceAtMost(tabs.lastIndex)
                                    } else if (index < activeIndex) {
                                        activeIndex -= 1
                                    }
                                    address = tabs[activeIndex].url
                                    webViewRef?.loadUrl(tabs[activeIndex].url)
                                },
                                modifier = Modifier.size(MaterialTheme.spacing.minTouch),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close tab",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                )
            }
            IconButton(onClick = {
                tabs.add(BrowserTab(id = nextId++, title = "New", url = "https://www.google.com"))
                activeIndex = tabs.lastIndex
                address = tabs[activeIndex].url
                webViewRef?.loadUrl(address)
            }) {
                Icon(Icons.Default.Add, contentDescription = "New tab")
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xxs),
        ) {
            IconButton(
                onClick = { webViewRef?.goBack() },
                enabled = canGoBack,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            IconButton(
                onClick = { webViewRef?.goForward() },
                enabled = canGoForward,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward") }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload")
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = {
                    val url = normalizeAddress(address)
                    address = url
                    if (activeIndex in tabs.indices) {
                        tabs[activeIndex] = tabs[activeIndex].copy(url = url)
                    }
                    sniffer.clear()
                    sniffed.clear()
                    webViewRef?.loadUrl(url)
                    scope.launch { app.container.settings.pushBrowserHistory(url) }
                },
            ) {
                Text("Go", style = MaterialTheme.typography.labelLarge)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { showHistory = !showHistory }) {
                Text(
                    if (showHistory) "Hide lists" else "Lists",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            // Primary download path: extract (yt-dlp) with confirm; direct page URL is secondary.
            Button(
                onClick = {
                    scope.launch {
                        val pageUrl = webViewRef?.url ?: address
                        when (val gate = UrlSafety.checkMediaUrl(pageUrl, resolveDns = false)) {
                            is UrlSafety.Check.Reject -> {
                                status = "URL blocked: ${gate.reason}"
                                return@launch
                            }
                            UrlSafety.Check.Ok -> Unit
                        }
                        extractLoading = true
                        status = "Extracting…"
                        try {
                            val cookies = cookieHeaderFor(pageUrl)
                            val result = withContext(Dispatchers.IO) {
                                app.container.extractor.extract(pageUrl, cookies)
                            }
                            when (result) {
                                is ExtractResult.Direct -> {
                                    pendingMediaUrl = result.url
                                    pendingMediaName = result.filename ?: "media.mp4"
                                    status = "Confirm to enqueue"
                                }
                                is ExtractResult.Choices -> {
                                    pendingChoices = result.items
                                    status = "Pick a quality"
                                }
                                is ExtractResult.Error -> {
                                    status = "Extract failed: ${result.message}"
                                }
                            }
                        } catch (t: Throwable) {
                            status = "Extract failed: ${t.message ?: "unknown error"}"
                        } finally {
                            extractLoading = false
                        }
                    }
                },
                enabled = !extractLoading,
            ) {
                if (extractLoading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Download, contentDescription = null)
                }
                Text(" Download", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(
                onClick = {
                    scope.launch {
                        val pageUrl = webViewRef?.url ?: address
                        val name = pageUrl.substringAfterLast('/').substringBefore('?')
                            .ifBlank { "download.bin" }
                        val dest = app.container.settings.settings.first().destination
                            .ifBlank { "library" }
                        app.container.coordinator.enqueueAndPump(
                            url = pageUrl,
                            filename = name,
                            destination = dest,
                            source = "browser-direct",
                        )
                        status = "Direct enqueue → $dest"
                    }
                },
            ) {
                Text("Page URL", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (showHistory) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xxs),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                    TextButton(onClick = {
                        val page = webViewRef?.url ?: address
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("url", page))
                        status = "Copied"
                    }) { Text("Copy link", style = MaterialTheme.typography.labelLarge) }
                    TextButton(onClick = {
                        val page = webViewRef?.url ?: address
                        scope.launch { app.container.settings.toggleBrowserBookmark(page) }
                    }) {
                        val page = webViewRef?.url ?: address
                        val marked = page in appSettings.browserBookmarks
                        Text(
                            if (marked) "Remove bookmark" else "Bookmark",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Text("Bookmarks", style = MaterialTheme.typography.titleSmall)
                if (appSettings.browserBookmarks.isEmpty()) {
                    Text("No bookmarks", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    appSettings.browserBookmarks.take(16).forEach { bm ->
                        TextButton(
                            onClick = {
                                address = bm
                                if (activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(url = bm)
                                }
                                sniffer.clear()
                                sniffed.clear()
                                webViewRef?.loadUrl(bm)
                            },
                        ) { Text(bm, maxLines = 1, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                Text("Recent", style = MaterialTheme.typography.titleSmall)
                if (appSettings.browserHistory.isEmpty()) {
                    Text("No history yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    appSettings.browserHistory.take(12).forEach { hist ->
                        TextButton(
                            onClick = {
                                address = hist
                                if (activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(url = hist)
                                }
                                sniffer.clear()
                                sniffed.clear()
                                webViewRef?.loadUrl(hist)
                                scope.launch { app.container.settings.pushBrowserHistory(hist) }
                            },
                        ) { Text(hist, maxLines = 1) }
                    }
                }
            }
        }

        val progress = currentTab().progress
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (status.isNotBlank()) {
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.sm),
            )
        }

        // Sniffed media candidates from this page (Browser tab only).
        if (sniffed.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xxs),
            ) {
                Text("Detected (${sniffed.size})", style = MaterialTheme.typography.titleSmall)
                sniffed.take(8).forEach { u ->
                    TextButton(
                        onClick = {
                            when (val gate = UrlSafety.checkMediaUrl(u, resolveDns = false)) {
                                is UrlSafety.Check.Reject -> status = "Blocked: ${gate.reason}"
                                UrlSafety.Check.Ok -> {
                                    pendingMediaUrl = u
                                    pendingMediaName = u.substringAfterLast('/').substringBefore('?')
                                        .ifBlank { "sniffed.mp4" }
                                    status = "Confirm sniffed URL"
                                }
                            }
                        },
                    ) {
                        Text(u.take(72) + if (u.length > 72) "…" else "", maxLines = 1)
                    }
                }
                TextButton(onClick = {
                    sniffer.clear()
                    sniffed.clear()
                    status = "Sniffer cleared"
                }) { Text("Clear detected") }
            }
        }

        pendingMediaUrl?.let { confirmUrl ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xxs),
            ) {
                Text("Enqueue this URL", style = MaterialTheme.typography.titleSmall)
                Text(
                    confirmUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val dest = app.container.settings.settings.first().destination
                                    .ifBlank { "library" }
                                app.container.coordinator.enqueueAndPump(
                                    url = confirmUrl,
                                    filename = pendingMediaName,
                                    destination = dest,
                                    source = "extract",
                                    resolvedUrl = confirmUrl,
                                )
                                status = "Enqueued → $dest"
                                pendingMediaUrl = null
                            }
                        },
                    ) { Text("Enqueue") }
                    TextButton(onClick = {
                        pendingMediaUrl = null
                        status = "Cancelled"
                    }) { Text("Cancel") }
                }
            }
        }

        if (pendingChoices.isNotEmpty()) {
            Column(
                Modifier.padding(
                    horizontal = MaterialTheme.spacing.sm,
                    vertical = MaterialTheme.spacing.xxs,
                ),
            ) {
                Text("Choose quality", style = MaterialTheme.typography.titleSmall)
                pendingChoices.forEachIndexed { index, item ->
                    TextButton(
                        onClick = {
                            pendingMediaUrl = item.url
                            pendingMediaName = item.label.ifBlank { "choice-$index" }
                                .let { if (it.contains('.')) it else "$it.${item.ext ?: "mp4"}" }
                            pendingChoices = emptyList()
                            status = "Confirm media URL to enqueue"
                        },
                    ) {
                        Text("${item.label}  ${item.url.take(48)}${if (item.url.length > 48) "…" else ""}")
                    }
                }
                TextButton(onClick = {
                    pendingChoices = emptyList()
                    status = "Dismissed"
                }) { Text("Dismiss") }
            }
        }

        AndroidView(
            factory = { ctx ->
                val container = android.widget.FrameLayout(ctx)
                // Cheap container first so WebView provider init runs on a later
                // frame (ANR mitigation).
                container.post {
                    val web = WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                if (activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(progress = newProgress)
                                }
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (title != null && activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(title = title.take(40))
                                }
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val u = request?.url?.toString() ?: return false
                                if (u.startsWith("https://") || u == "about:blank") return false
                                return true
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): android.webkit.WebResourceResponse? {
                                val hit = sniffer.onRequest(request)
                                if (hit != null &&
                                    UrlSafety.checkMediaUrl(hit, resolveDns = false) is UrlSafety.Check.Ok
                                ) {
                                    // Post to main so Compose state updates safely.
                                    view?.post {
                                        if (hit !in sniffed) sniffed.add(hit)
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (url != null) {
                                    address = url
                                    if (activeIndex in tabs.indices) {
                                        tabs[activeIndex] = tabs[activeIndex].copy(url = url)
                                    }
                                }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                if (url != null && activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(url = url, progress = 100)
                                    address = url
                                }
                            }
                        }
                        val start = currentTab().url
                        if (start.startsWith("https://") || start == "about:blank") {
                            loadUrl(start)
                        } else {
                            loadUrl("about:blank")
                        }
                    }
                    container.addView(
                        web,
                        android.widget.FrameLayout.LayoutParams(
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                        ),
                    )
                    webViewRef = web
                }
                container
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            update = { /* webViewRef owned by factory post */ },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }
}
