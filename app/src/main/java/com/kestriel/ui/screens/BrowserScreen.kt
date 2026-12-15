package com.kestriel.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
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
import com.kestriel.ui.theme.spacing
import com.kestriel.cobalt.CobaltResult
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
    // Cobalt media URL pending user confirm before enqueue (SSRF / transparency).
    var pendingCobaltUrl by remember { mutableStateOf<String?>(null) }
    var pendingCobaltName by remember { mutableStateOf("cobalt.bin") }
    var pendingCobaltItems by remember { mutableStateOf<List<com.kestriel.cobalt.CobaltPickerItem>>(emptyList()) }
    val appSettings by app.container.settings.settings.collectAsState(initial = com.kestriel.data.settings.AppSettings())
    var showHistory by remember { mutableStateOf(false) }
    var cobaltLoading by remember { mutableStateOf(false) }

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

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.xs, vertical = MaterialTheme.spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, tab ->
                FilterChip(
                    selected = i == activeIndex,
                    onClick = {
                        activeIndex = i
                        address = tab.url
                        webViewRef?.loadUrl(tab.url)
                    },
                    label = {
                        Text(
                            tab.title.take(18).ifBlank { "Tab ${tab.id}" },
                            maxLines = 1,
                        )
                    },
                    trailingIcon = {
                        if (tabs.size > 1) {
                            IconButton(
                                onClick = {
                                    val closingActive = i == activeIndex
                                    tabs.removeAt(i)
                                    if (tabs.isEmpty()) {
                                        tabs.add(BrowserTab(id = nextId++, url = "about:blank"))
                                        activeIndex = 0
                                    } else if (closingActive) {
                                        activeIndex = (i - 1).coerceAtLeast(0)
                                    } else if (i < activeIndex) {
                                        activeIndex -= 1
                                    }
                                    address = currentTab().url
                                    webViewRef?.loadUrl(currentTab().url)
                                },
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close tab")
                            }
                        }
                    },
                )
            }
            IconButton(
                onClick = {
                    tabs.add(BrowserTab(id = nextId++, url = "about:blank", title = "New tab"))
                    activeIndex = tabs.lastIndex
                    address = "about:blank"
                    webViewRef?.loadUrl("about:blank")
                },
            ) {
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
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            IconButton(
                onClick = { webViewRef?.goForward() },
                enabled = canGoForward,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
            }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload")
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
                label = { Text("Address") },
            )
            Button(
                onClick = {
                    val target = normalizeAddress(address)
                    address = target
                    if (activeIndex in tabs.indices) {
                        tabs[activeIndex] = tabs[activeIndex].copy(url = target)
                    }
                    webViewRef?.loadUrl(target)
                    scope.launch { app.container.settings.pushBrowserHistory(target) }
                },
            ) { Text("Go", style = MaterialTheme.typography.labelLarge) }
            TextButton(onClick = { showHistory = !showHistory }) {
                Text(
                    if (showHistory) "Close" else "Bookmarks",
                    style = MaterialTheme.typography.labelLarge,
                )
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

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.xs, vertical = MaterialTheme.spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
        ) {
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
                        status = "Direct enqueue → $dest: $pageUrl"
                    }
                },
            ) {
                Icon(Icons.Default.Download, contentDescription = "Download")
                Text(" Direct")
            }
            TextButton(
                onClick = {
                    scope.launch {
                        val pageUrl = webViewRef?.url ?: address
                        val snap = app.container.settings.settings.first()
                        if (snap.cobaltUrl.isBlank()) {
                            status = "Set Cobalt URL in Settings first"
                            return@launch
                        }
                        cobaltLoading = true
                        status = "Asking Cobalt…"
                        val result = try {
                            withContext(Dispatchers.IO) {
                                app.container.cobalt.request(snap.cobaltUrl, snap.cobaltKey, pageUrl)
                            }
                        } finally {
                            cobaltLoading = false
                        }
                        when (result) {
                            is CobaltResult.Tunnel -> {
                                pendingCobaltUrl = result.url
                                pendingCobaltName = result.filename ?: "cobalt.bin"
                                status = "Confirm Cobalt URL to enqueue"
                            }
                            is CobaltResult.Redirect -> {
                                pendingCobaltUrl = result.url
                                pendingCobaltName = result.filename ?: "cobalt.bin"
                                status = "Confirm Cobalt URL to enqueue"
                            }
                            is CobaltResult.Picker -> {
                                if (result.items.isEmpty()) {
                                    status = "Empty picker"
                                    pendingCobaltItems = emptyList()
                                } else {
                                    pendingCobaltItems = result.items
                                    pendingCobaltUrl = null
                                    status = "Pick quality (${result.items.size} options)"
                                }
                            }
                            is CobaltResult.Error -> status = result.message
                        }
                    }
                },
            ) { Text("Cobalt") }
        }
        if (cobaltLoading) {
            Row(
                Modifier.padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(MaterialTheme.spacing.iconSm), strokeWidth = MaterialTheme.spacing.stroke)
                Text("Working with Cobalt…", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (status.isNotBlank()) {
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.sm),
            )
        }
        val confirmUrl = pendingCobaltUrl
        if (confirmUrl != null) {
            Column(Modifier.padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xxs)) {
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
                                    filename = pendingCobaltName,
                                    destination = dest,
                                    source = "cobalt",
                                    resolvedUrl = confirmUrl,
                                )
                                status = "Enqueued → $dest: $confirmUrl"
                                pendingCobaltUrl = null
                            }
                        },
                    ) { Text("Enqueue") }
                    TextButton(onClick = { pendingCobaltUrl = null; status = "Cancelled" }) {
                        Text("Cancel")
                    }
                }
            }
        }
        if (pendingCobaltItems.isNotEmpty()) {
            Column(Modifier.padding(horizontal = MaterialTheme.spacing.sm, vertical = MaterialTheme.spacing.xxs)) {
                Text("Cobalt qualities", style = MaterialTheme.typography.titleSmall)
                pendingCobaltItems.forEachIndexed { index, item ->
                    val label = buildString {
                        append(item.type.ifBlank { "item" })
                        append("  ")
                        append(item.url.take(64))
                        if (item.url.length > 64) append("…")
                    }
                    TextButton(
                        onClick = {
                            pendingCobaltUrl = item.url
                            pendingCobaltName = "cobalt-${item.type.ifBlank { "pick" }}-$index.bin"
                            pendingCobaltItems = emptyList()
                            status = "Confirm Cobalt URL to enqueue"
                        },
                    ) { Text(label) }
                }
                TextButton(onClick = {
                    pendingCobaltItems = emptyList()
                    status = "Picker dismissed"
                }) { Text("Dismiss") }
            }
        }

        AndroidView(
            factory = { ctx ->
                // Cheap container first so WebView provider init runs on a later
                // main-looper turn (ANR finding 2 — avoid barrier stall on first frame).
                val container = android.widget.FrameLayout(ctx)
                container.post {
                    if (webViewRef != null) return@post
                    val web = WebView(ctx).apply {
                        val ws = this.settings
                        ws.javaScriptEnabled = true
                        ws.domStorageEnabled = true
                        ws.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        ws.allowFileAccess = false
                        ws.allowContentAccess = false
                        ws.cacheMode = WebSettings.LOAD_DEFAULT
                        ws.userAgentString = ws.userAgentString + " Kestriel/1.0"
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                if (activeIndex in tabs.indices) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(progress = newProgress)
                                }
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (activeIndex in tabs.indices && !title.isNullOrBlank()) {
                                    tabs[activeIndex] = tabs[activeIndex].copy(title = title)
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
                                // Block non-https navigations (security F4).
                                return true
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

        DisposableEffect(Unit) {
            onDispose {
                val web = webViewRef
                webViewRef = null
                if (web != null) {
                    // Detach before destroy to avoid barrier / Chromium deadlock (ANR).
                    (web.parent as? android.view.ViewGroup)?.removeView(web)
                    web.stopLoading()
                    web.destroy()
                }
            }
        }
    }
}
