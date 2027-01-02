package com.kobrix.code.engine.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.kobrix.code.core.model.BrowserBookmark
import com.kobrix.code.core.model.BrowserDownloadItem
import com.kobrix.code.core.model.BrowserExtensionItem
import com.kobrix.code.core.model.BrowserHistoryEntry
import com.kobrix.code.core.model.BrowserTabState
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.WorkspaceManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class BrowserActionLogItem(
    val id: String,
    val action: String,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * 100% on-device Chrome-style Interactive & Multi-Tab Browser Engine.
 * Combines Chrome tabs, History, Bookmarks, Downloads, Find-in-page, Ad-Shield,
 * and JS Extensions/Userscripts with autonomous AI DOM tools (SNAPSHOT_JS / CLICK_JS / TYPE_JS).
 */
class BrowserController(
    private val context: Context,
    private val repo: ProviderCatalogRepository,
    private val workspace: WorkspaceManager
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadHttp = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val webViewsByTab = linkedMapOf<String, WebView>()
    private val pageLoadDeferreds = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private val initialTabId = "tab-1"
    private val agentTabId = "agent-tab"
    private val _tabs = MutableStateFlow(listOf(BrowserTabState(id = initialTabId)))
    val tabs: StateFlow<List<BrowserTabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTabId)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _currentUrl = MutableStateFlow("kobrix://newtab")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _pageTitle = MutableStateFlow("New Tab")
    val pageTitle: StateFlow<String> = _pageTitle.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadProgress = MutableStateFlow(0)
    val loadProgress: StateFlow<Int> = _loadProgress.asStateFlow()

    private val _isDesktopMode = MutableStateFlow(false)
    val isDesktopMode: StateFlow<Boolean> = _isDesktopMode.asStateFlow()

    private val _aiAccessEnabled = MutableStateFlow(repo.isBrowserAiAccessEnabled())
    val aiAccessEnabled: StateFlow<Boolean> = _aiAccessEnabled.asStateFlow()

    private val _aiActive = MutableStateFlow(false)
    val aiActive: StateFlow<Boolean> = _aiActive.asStateFlow()

    private val _watchLiveOpen = MutableStateFlow(false)
    val watchLiveOpen: StateFlow<Boolean> = _watchLiveOpen.asStateFlow()

    private val _pendingUserPrompt = MutableStateFlow<String?>(null)
    val pendingUserPrompt: StateFlow<String?> = _pendingUserPrompt.asStateFlow()
    private var userResumeDeferred: CompletableDeferred<String>? = null

    private val _consoleLogs = MutableStateFlow<List<String>>(emptyList())
    val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    private val _actionLogs = MutableStateFlow<List<BrowserActionLogItem>>(emptyList())
    val actionLogs: StateFlow<List<BrowserActionLogItem>> = _actionLogs.asStateFlow()

    private val _history = MutableStateFlow(repo.loadBrowserHistory())
    val history: StateFlow<List<BrowserHistoryEntry>> = _history.asStateFlow()

    private val _bookmarks = MutableStateFlow(repo.loadBrowserBookmarks())
    val bookmarks: StateFlow<List<BrowserBookmark>> = _bookmarks.asStateFlow()

    private val _downloads = MutableStateFlow(repo.loadBrowserDownloads())
    val downloads: StateFlow<List<BrowserDownloadItem>> = _downloads.asStateFlow()

    private val netBlocker = NetRequestBlocker()
    private val extensionsRootDir = File(context.filesDir, "chrome_extensions").apply { mkdirs() }

    private val _extensions = MutableStateFlow(repo.loadBrowserExtensions())
    val extensions: StateFlow<List<BrowserExtensionItem>> = _extensions.asStateFlow()

    private val _extInstallStatus = MutableStateFlow<String?>(null)
    val extInstallStatus: StateFlow<String?> = _extInstallStatus.asStateFlow()

    private val _findStatus = MutableStateFlow<Pair<Int, Int>>(0 to 0)
    val findStatus: StateFlow<Pair<Int, Int>> = _findStatus.asStateFlow()

    init {
        reloadDnrRules()
    }

    private fun reloadDnrRules() {
        val dirs = _extensions.value
            .filter { it.enabled && it.unpackedDirPath.isNotBlank() }
            .map { File(it.unpackedDirPath) }
        netBlocker.reloadFromDirs(dirs)
    }

    fun setAiAccessEnabled(enabled: Boolean) {
        _aiAccessEnabled.value = enabled
        repo.setBrowserAiAccessEnabled(enabled)
    }

    fun setWatchLiveOpen(open: Boolean) {
        _watchLiveOpen.value = open
    }

    fun clearConsole() {
        _consoleLogs.value = emptyList()
    }

    fun resumeFromUserPrompt(note: String = "User completed action in browser") {
        _pendingUserPrompt.value = null
        userResumeDeferred?.complete(note)
        userResumeDeferred = null
    }

    // ─── Multi-Tab Management ────────────────────────────────────────

    fun createNewTab(
        url: String = "kobrix://newtab",
        incognito: Boolean = false,
        isAgent: Boolean = false,
        switchToIt: Boolean = true,
        customId: String? = null
    ): String {
        val id = customId ?: "tab-${System.currentTimeMillis()}-${(Math.random() * 1000).toInt()}"
        val tab = BrowserTabState(
            id = id,
            title = when {
                isAgent -> "AI Agent"
                incognito -> "Incognito"
                else -> "New Tab"
            },
            url = url,
            isIncognito = incognito,
            isAgent = isAgent
        )
        _tabs.update { current ->
            val withoutDup = current.filterNot { it.id == id }
            (withoutDup + tab).takeLast(12)
        }
        if (switchToIt) {
            switchTab(id)
        }
        if (url != "kobrix://newtab" && url != "about:blank") {
            if (switchToIt) {
                navigateManual(url)
            } else {
                loadUrlInTab(id, url)
            }
        }
        return id
    }

    /** Dedicated isolated tab for AI agent browser automation so manual tabs stay undisturbed. */
    fun ensureAgentTab(): String {
        val existing = _tabs.value.firstOrNull { it.id == agentTabId }
        if (existing != null) return existing.id
        return createNewTab(
            url = "kobrix://newtab",
            incognito = false,
            isAgent = true,
            switchToIt = false,
            customId = agentTabId
        )
    }

    private fun loadUrlInTab(tabId: String, rawUrl: String) {
        val target = normalizeTarget(rawUrl)
        updateTab(tabId) { it.copy(url = target, isLoading = true) }
        if (tabId == _activeTabId.value) _currentUrl.value = target
        mainHandler.post {
            val wv = getOrCreateWebView(tabId)
            wv.loadUrl(target)
        }
    }

    fun switchTab(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = tab.id
        _currentUrl.value = tab.url
        _pageTitle.value = tab.title
        _isDesktopMode.value = tab.isDesktop
        _isLoading.value = tab.isLoading
    }

    fun closeTab(tabId: String) {
        mainHandler.post {
            webViewsByTab.remove(tabId)?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTabState(id = "tab-${System.currentTimeMillis()}")
            _tabs.value = listOf(fresh)
            switchTab(fresh.id)
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                switchTab(remaining.last().id)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(tabId: String = _activeTabId.value): WebView {
        check(Looper.myLooper() == Looper.getMainLooper()) { "Must obtain WebView on main thread" }
        val isDark = repo.isDarkTheme()
        val surfaceBg = if (isDark) android.graphics.Color.parseColor("#1F2024") else android.graphics.Color.WHITE
        webViewsByTab[tabId]?.let { existing ->
            existing.setBackgroundColor(surfaceBg)
            return existing
        }

        val isIncognito = _tabs.value.firstOrNull { it.id == tabId }?.isIncognito == true
        return WebView(context.applicationContext).apply {
            setBackgroundColor(surfaceBg)
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = !isIncognito
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(true)
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                settings.forceDark = if (isDark) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
            }
            applyUserAgent(this, _isDesktopMode.value)

            setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
                _findStatus.value = (if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0) to numberOfMatches
            }

            setDownloadListener { dlUrl, userAgent, contentDisposition, mimetype, contentLength ->
                val guessed = URLUtil.guessFileName(dlUrl, contentDisposition, mimetype)
                startDownload(dlUrl, guessed, mimetype ?: "application/octet-stream", userAgent, contentLength)
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val reqUrl = request?.url?.toString() ?: return null
                    val adShieldOn = _extensions.value.any { it.id == "ext-adshield" && it.enabled }
                    val resourceType = NetRequestBlocker.inferResourceType(
                        url = reqUrl,
                        accept = request.requestHeaders?.get("Accept"),
                        isMainFrame = request.isForMainFrame
                    )
                    if (netBlocker.shouldBlock(
                            requestUrl = reqUrl,
                            pageUrl = _currentUrl.value,
                            resourceType = resourceType,
                            isMainFrame = request.isForMainFrame,
                            builtInEnabled = adShieldOn
                        )
                    ) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    updateTab(tabId) {
                        it.copy(
                            isLoading = true,
                            url = url ?: it.url,
                            canGoBack = view?.canGoBack() ?: it.canGoBack,
                            canGoForward = view?.canGoForward() ?: it.canGoForward
                        )
                    }
                    if (tabId == _activeTabId.value) {
                        _isLoading.value = true
                        if (!url.isNullOrBlank()) _currentUrl.value = url
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val resolvedUrl = url ?: _currentUrl.value
                    val resolvedTitle = view?.title?.takeIf { it.isNotBlank() } ?: resolvedUrl
                    updateTab(tabId) {
                        it.copy(
                            isLoading = false,
                            url = resolvedUrl,
                            title = resolvedTitle,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                    if (tabId == _activeTabId.value) {
                        _isLoading.value = false
                        _currentUrl.value = resolvedUrl
                        _pageTitle.value = resolvedTitle
                    }

                    // Inject enabled Chrome-style extensions (Dark Reader, DevTools, custom userscripts)
                    view?.let { injectEnabledExtensions(it) }

                    // Save history unless tab is incognito or newtab
                    val incognitoTab = _tabs.value.firstOrNull { it.id == tabId }?.isIncognito == true
                    if (!incognitoTab && resolvedUrl.isNotBlank() && resolvedUrl != "about:blank" && !resolvedUrl.startsWith("kobrix://")) {
                        recordHistory(resolvedTitle, resolvedUrl)
                    }

                    pageLoadDeferreds.remove(tabId)?.complete(Unit)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean {
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val parentTab = _tabs.value.firstOrNull { it.id == tabId }
                    val isAgentParent = parentTab?.isAgent == true
                    val newTabId = createNewTab(
                        url = "about:blank",
                        incognito = parentTab?.isIncognito == true,
                        isAgent = isAgentParent,
                        switchToIt = !isAgentParent
                    )
                    val newWebView = getOrCreateWebView(newTabId)
                    transport.webView = newWebView
                    resultMsg.sendToTarget()
                    return true
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (tabId == _activeTabId.value) _loadProgress.value = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        updateTab(tabId) { it.copy(title = title) }
                        if (tabId == _activeTabId.value) _pageTitle.value = title
                    }
                }

                override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                    if (cm != null) {
                        val entry = "[${cm.messageLevel().name}] ${cm.message()} (L${cm.lineNumber()})"
                        _consoleLogs.update { (it + entry).takeLast(120) }
                    }
                    return true
                }
            }
            webViewsByTab[tabId] = this
        }
    }

    private fun applyUserAgent(wv: WebView, desktop: Boolean) {
        wv.settings.userAgentString = if (desktop) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        } else {
            "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
        }
        wv.settings.useWideViewPort = desktop
        wv.settings.loadWithOverviewMode = desktop
    }

    fun navigateManual(input: String) {
        val target = normalizeTarget(input)
        val tabId = _activeTabId.value
        if (target == "kobrix://newtab") {
            updateTab(tabId) { it.copy(url = "kobrix://newtab", title = "New Tab", isLoading = false) }
            _currentUrl.value = "kobrix://newtab"
            _pageTitle.value = "New Tab"
            _isLoading.value = false
            return
        }

        _currentUrl.value = target
        updateTab(tabId) { it.copy(url = target, isLoading = true) }

        mainHandler.post {
            val wv = getOrCreateWebView(tabId)
            if (target.startsWith("file://")) {
                val file = runCatching { File(URI(target)) }.getOrNull()
                if (file != null && file.exists()) {
                    val html = runCatching { file.readText() }.getOrElse { "<h1>Read error</h1>" }
                    val base = "file://${file.parentFile?.absolutePath ?: workspace.activeDir().absolutePath}/"
                    wv.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
                    _pageTitle.value = file.name
                    return@post
                }
            }
            wv.loadUrl(target)
        }
    }

    fun goHomeNewTab() = navigateManual("kobrix://newtab")

    fun goBack() {
        mainHandler.post {
            val wv = webViewsByTab[_activeTabId.value]
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
            } else if (_currentUrl.value != "kobrix://newtab") {
                goHomeNewTab()
            }
        }
    }

    fun goForward() {
        mainHandler.post { webViewsByTab[_activeTabId.value]?.takeIf { it.canGoForward() }?.goForward() }
    }

    fun reload() {
        if (_currentUrl.value == "kobrix://newtab") return
        mainHandler.post { webViewsByTab[_activeTabId.value]?.reload() }
    }

    fun toggleDesktopMode() {
        val next = !_isDesktopMode.value
        _isDesktopMode.value = next
        updateTab(_activeTabId.value) { it.copy(isDesktop = next) }
        mainHandler.post {
            val wv = getOrCreateWebView(_activeTabId.value)
            applyUserAgent(wv, next)
            if (_currentUrl.value != "kobrix://newtab") wv.reload()
        }
    }

    // ─── Find in Page ────────────────────────────────────────────────

    fun findInPage(query: String) {
        mainHandler.post {
            val wv = webViewsByTab[_activeTabId.value] ?: return@post
            if (query.isBlank()) {
                wv.clearMatches()
                _findStatus.value = 0 to 0
            } else {
                wv.findAllAsync(query)
            }
        }
    }

    fun findNext(forward: Boolean) {
        mainHandler.post { webViewsByTab[_activeTabId.value]?.findNext(forward) }
    }

    // ─── History & Bookmarks ─────────────────────────────────────────

    private fun recordHistory(title: String, url: String) {
        val cleanTitle = title.ifBlank { url }.take(90)
        val entry = BrowserHistoryEntry(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            url = url
        )
        _history.update { list ->
            val dedup = list.filterNot { it.url == url && (System.currentTimeMillis() - it.visitedAtMs) < 30_000L }
            (listOf(entry) + dedup).take(250)
        }
        repo.saveBrowserHistory(_history.value)
    }

    fun deleteHistoryItem(id: String) {
        _history.update { it.filterNot { h -> h.id == id } }
        repo.saveBrowserHistory(_history.value)
    }

    fun clearHistory() {
        _history.value = emptyList()
        repo.saveBrowserHistory(emptyList())
    }

    fun toggleBookmarkCurrent() {
        val url = _currentUrl.value
        if (url.isBlank() || url.startsWith("kobrix://")) return
        val existing = _bookmarks.value.firstOrNull { it.url == url }
        val updated = if (existing != null) {
            _bookmarks.value.filterNot { it.id == existing.id }
        } else {
            listOf(BrowserBookmark(UUID.randomUUID().toString(), _pageTitle.value.ifBlank { url }, url)) + _bookmarks.value
        }
        _bookmarks.value = updated
        repo.saveBrowserBookmarks(updated)
    }

    fun deleteBookmark(id: String) {
        val updated = _bookmarks.value.filterNot { it.id == id }
        _bookmarks.value = updated
        repo.saveBrowserBookmarks(updated)
    }

    // ─── Downloads ───────────────────────────────────────────────────

    private fun downloadsDir(): File {
        val publicDir = runCatching {
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            File(dl, "KobrixBrowser").apply { mkdirs() }.takeIf { it.exists() && it.canWrite() }
        }.getOrNull()
        return publicDir ?: (context.getExternalFilesDir("downloads") ?: File(context.filesDir, "downloads")).apply { mkdirs() }
    }

    fun downloadCurrentPage() {
        val url = _currentUrl.value
        if (url.isBlank() || url.startsWith("kobrix://")) return
        mainHandler.post {
            val wv = webViewsByTab[_activeTabId.value] ?: return@post
            wv.evaluateJavascript("document.documentElement.outerHTML") { rawHtml ->
                ioScope.launch {
                    val unescaped = runCatching { JSONObject("{\"h\":$rawHtml}").getString("h") }.getOrDefault(rawHtml)
                    val safeName = (_pageTitle.value.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(32).ifBlank { "page" }) + ".html"
                    val out = File(downloadsDir(), safeName)
                    out.writeText(unescaped)
                    val item = BrowserDownloadItem(
                        id = UUID.randomUUID().toString(),
                        fileName = out.name,
                        url = url,
                        filePath = out.absolutePath,
                        mimeType = "text/html",
                        sizeBytes = out.length(),
                        status = "Completed"
                    )
                    _downloads.update { listOf(item) + it }
                    repo.saveBrowserDownloads(_downloads.value)
                }
            }
        }
    }

    private fun startDownload(dlUrl: String, fileName: String, mimeType: String, userAgent: String, expectedLen: Long) {
        val id = UUID.randomUUID().toString()
        val destFile = File(downloadsDir(), fileName.ifBlank { "download_${System.currentTimeMillis()}" })
        val placeholder = BrowserDownloadItem(
            id = id,
            fileName = destFile.name,
            url = dlUrl,
            filePath = destFile.absolutePath,
            mimeType = mimeType,
            sizeBytes = expectedLen.coerceAtLeast(0L),
            status = "Downloading…"
        )
        _downloads.update { listOf(placeholder) + it }
        repo.saveBrowserDownloads(_downloads.value)

        ioScope.launch {
            val ok = runCatching {
                val req = Request.Builder().url(dlUrl).header("User-Agent", userAgent).build()
                downloadHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.byteStream()?.use { inp ->
                        FileOutputStream(destFile).use { out -> inp.copyTo(out) }
                    }
                }
                true
            }
            _downloads.update { list ->
                list.map {
                    if (it.id == id) {
                        if (ok.isSuccess) it.copy(status = "Completed", sizeBytes = destFile.length())
                        else it.copy(status = "Failed: ${ok.exceptionOrNull()?.message}")
                    } else it
                }
            }
            repo.saveBrowserDownloads(_downloads.value)
        }
    }

    fun deleteDownload(id: String) {
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null) runCatching { File(item.filePath).delete() }
        _downloads.update { it.filterNot { d -> d.id == id } }
        repo.saveBrowserDownloads(_downloads.value)
    }

    // ─── Chrome-style Extensions & Site Data ─────────────────────────

    fun toggleExtension(id: String) {
        val updated = _extensions.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _extensions.value = updated
        repo.saveBrowserExtensions(updated)
        reloadDnrRules()
        reload()
    }

    fun installChromeExtensionFromWebStore(urlOrId: String) {
        _extInstallStatus.value = "Downloading from Chrome Web Store…"
        ioScope.launch {
            runCatching {
                ChromeExtInstaller.installFromWebStore(urlOrId, extensionsRootDir)
            }.onSuccess { res ->
                val updated = listOf(res.extensionItem) + _extensions.value.filterNot { it.id == res.extensionItem.id }
                _extensions.value = updated
                repo.saveBrowserExtensions(updated)
                reloadDnrRules()
                _extInstallStatus.value = res.note
                reload()
            }.onFailure { err ->
                _extInstallStatus.value = "Error: ${err.message}"
            }
        }
    }

    fun installChromeExtensionFromUri(uri: android.net.Uri) {
        _extInstallStatus.value = "Installing package…"
        ioScope.launch {
            runCatching {
                val inp = context.contentResolver.openInputStream(uri) ?: error("Cannot read selected file")
                ChromeExtInstaller.installFromStream(inp, origin = uri.toString(), extensionsRoot = extensionsRootDir)
            }.onSuccess { res ->
                val updated = listOf(res.extensionItem) + _extensions.value.filterNot { it.id == res.extensionItem.id }
                _extensions.value = updated
                repo.saveBrowserExtensions(updated)
                reloadDnrRules()
                _extInstallStatus.value = res.note
                reload()
            }.onFailure { err ->
                _extInstallStatus.value = "Error: ${err.message}"
            }
        }
    }

    fun addCustomExtension(name: String, description: String, scriptJs: String) {
        val ext = BrowserExtensionItem(
            id = "ext-${System.currentTimeMillis()}",
            name = name.trim(),
            description = description.trim().ifBlank { "Custom Chrome-style JS extension" },
            version = "1.0",
            enabled = true,
            isBuiltIn = false,
            scriptJs = scriptJs.trim()
        )
        val updated = listOf(ext) + _extensions.value
        _extensions.value = updated
        repo.saveBrowserExtensions(updated)
        reload()
    }

    fun deleteExtension(id: String) {
        val target = _extensions.value.firstOrNull { it.id == id && !it.isBuiltIn }
        if (target != null && target.unpackedDirPath.isNotBlank()) {
            runCatching { File(target.unpackedDirPath).deleteRecursively() }
        }
        val updated = _extensions.value.filterNot { it.id == id && !it.isBuiltIn }
        _extensions.value = updated
        repo.saveBrowserExtensions(updated)
        reloadDnrRules()
    }

    fun clearSiteDataAndCookies() {
        mainHandler.post {
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
            webViewsByTab.values.forEach { it.clearCache(true) }
        }
    }

    private fun injectEnabledExtensions(wv: WebView) {
        _extensions.value.filter { it.enabled && it.scriptJs.isNotBlank() }.forEach { ext ->
            wv.evaluateJavascript(ext.scriptJs, null)
        }
    }

    private fun isBlockedAdHost(lowerUrl: String): Boolean =
        AD_BLOCK_PATTERNS.any { lowerUrl.contains(it) }

    // ─── Autonomous AI Browser Actions ───────────────────────────────

    suspend fun executeAiAction(
        action: String,
        url: String = "",
        refOrSelector: String = "",
        text: String = "",
        direction: String = "down",
        submit: Boolean = false,
        promptMessage: String = ""
    ): String {
        if (!_aiAccessEnabled.value) {
            return "Blocked: AI Browser Access is turned OFF. Ask the user to turn it ON in Browser."
        }

        _aiActive.value = true
        logAction(action, url.ifBlank { refOrSelector }.ifBlank { direction }.ifBlank { promptMessage })
        val agentTab = ensureAgentTab()

        return try {
            when (action.lowercase()) {
                "open" -> {
                    require(url.isNotBlank()) { "url is required for open" }
                    val normalized = normalizeTarget(url)
                    withContext(Dispatchers.Main) {
                        val wv = getOrCreateWebView(agentTab)
                        val waiter = CompletableDeferred<Unit>()
                        pageLoadDeferreds[agentTab] = waiter
                        updateTab(agentTab) { it.copy(url = normalized, isLoading = true) }
                        if (agentTab == _activeTabId.value) _currentUrl.value = normalized
                        if (normalized.startsWith("file://")) {
                            val file = File(URI(normalized))
                            if (file.exists()) {
                                val html = file.readText()
                                val base = "file://${file.parentFile?.absolutePath ?: workspace.activeDir().absolutePath}/"
                                wv.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
                            } else {
                                wv.loadUrl(normalized)
                            }
                        } else {
                            wv.loadUrl(normalized)
                        }
                        runCatching { withTimeout(12_000) { waiter.await() } }
                        delay(350)
                    }
                    readSnapshot(agentTab)
                }

                "read" -> readSnapshot(agentTab)

                "click" -> {
                    require(refOrSelector.isNotBlank()) { "selector or ref index is required for click" }
                    val jsResult = evalJs(buildClickJs(refOrSelector), agentTab)
                    delay(700)
                    "Click result: $jsResult\n\n${readSnapshot(agentTab)}"
                }

                "type" -> {
                    require(refOrSelector.isNotBlank()) { "selector or ref index is required for type" }
                    val resolvedSecret = resolveVaultPlaceholders(text, agentTab)
                    val jsResult = evalJs(buildTypeJs(refOrSelector, resolvedSecret, submit), agentTab)
                    if (submit) delay(800) else delay(250)
                    "Type result: $jsResult\n\n${readSnapshot(agentTab)}"
                }

                "scroll" -> {
                    val jsResult = evalJs(buildScrollJs(direction), agentTab)
                    delay(350)
                    "$jsResult\n\n${readSnapshot(agentTab)}"
                }

                "desktop" -> {
                    val next = !(direction.equals("off", true) || direction.equals("mobile", true))
                    withContext(Dispatchers.Main) {
                        updateTab(agentTab) { it.copy(isDesktop = next) }
                        if (agentTab == _activeTabId.value) _isDesktopMode.value = next
                        val wv = getOrCreateWebView(agentTab)
                        applyUserAgent(wv, next)
                        val waiter = CompletableDeferred<Unit>()
                        pageLoadDeferreds[agentTab] = waiter
                        wv.reload()
                        runCatching { withTimeout(10_000) { waiter.await() } }
                        delay(350)
                    }
                    "Desktop mode = $next\n\n${readSnapshot(agentTab)}"
                }

                "screenshot" -> captureScreenshot(agentTab)

                "ask_user" -> {
                    val msg = promptMessage.ifBlank {
                        "Please sign in or complete the required verification in the browser, then tap Resume AI."
                    }
                    switchTab(agentTab)
                    _watchLiveOpen.value = true
                    val waiter = CompletableDeferred<String>()
                    userResumeDeferred = waiter
                    _pendingUserPrompt.value = msg
                    val note = waiter.await()
                    "$note\n\n${readSnapshot(agentTab)}"
                }

                else -> "Unsupported browser action '$action'. Use: open, read, click, type, scroll, desktop, screenshot, ask_user."
            }
        } finally {
            _aiActive.value = false
        }
    }

    private fun resolveVaultPlaceholders(rawText: String, tabId: String = _activeTabId.value): String {
        if (!rawText.contains("{{saved_password}}") && !rawText.contains("{{saved_username}}")) return rawText
        val tabUrl = _tabs.value.firstOrNull { it.id == tabId }?.url ?: _currentUrl.value
        val host = runCatching { URI(tabUrl).host.orEmpty().lowercase() }.getOrDefault("")
        val vault = repo.loadBrowserLogins()
        val entry = vault.firstOrNull { host.contains(it.domain.lowercase()) || it.domain.lowercase().contains(host) }
            ?: vault.firstOrNull()
        return rawText
            .replace("{{saved_username}}", entry?.username ?: "")
            .replace("{{saved_password}}", entry?.password ?: "")
    }

    fun isHighRiskPurchaseClick(refOrSelector: String, labelHint: String = ""): Boolean {
        val combined = "$refOrSelector $labelHint".lowercase()
        val buyRegex = Regex("\\b(buy now|place order|confirm pay|pay now|checkout|complete purchase|send money|transfer)\\b")
        return buyRegex.containsMatchIn(combined)
    }

    private suspend fun readSnapshot(tabId: String = _activeTabId.value): String {
        val raw = evalJs(SNAPSHOT_JS, tabId)
        val tabUrl = _tabs.value.firstOrNull { it.id == tabId }?.url ?: _currentUrl.value
        val tabDesktop = _tabs.value.firstOrNull { it.id == tabId }?.isDesktop ?: _isDesktopMode.value
        return runCatching {
            val unescaped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONObject("{\"v\":$raw}").getString("v")
            } else raw
            val obj = JSONObject(unescaped)
            val title = obj.optString("title", "(untitled)")
            val url = obj.optString("url", tabUrl)
            val text = obj.optString("text", "")
            val items = obj.optJSONArray("items") ?: JSONArray()
            buildString {
                appendLine("Title: $title")
                appendLine("URL: $url")
                appendLine("Desktop: $tabDesktop")
                appendLine("\nInteractive Elements:")
                for (i in 0 until items.length()) {
                    val el = items.getJSONObject(i)
                    appendLine("[${el.optInt("ref")}] <${el.optString("tag")}> ${el.optString("label")} (selector: ${el.optString("selector")})")
                }
                appendLine("\nVisible Text:")
                appendLine(text)
            }
        }.getOrElse { raw }
    }

    private suspend fun captureScreenshot(tabId: String = _activeTabId.value): String = withContext(Dispatchers.Main) {
        val wv = getOrCreateWebView(tabId)
        val tabUrl = _tabs.value.firstOrNull { it.id == tabId }?.url ?: _currentUrl.value
        val w = wv.width.coerceAtLeast(1080)
        val h = wv.height.coerceAtLeast(1600)
        if (wv.width == 0 || wv.height == 0) {
            wv.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY)
            )
            wv.layout(0, 0, w, h)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        wv.draw(canvas)

        val shotsDir = File(workspace.activeDir(), ".kobrix/screenshots").apply { mkdirs() }
        val outFile = File(shotsDir, "browser_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
        }
        bmp.recycle()
        "Saved screenshot: .kobrix/screenshots/${outFile.name} (${w}x${h}) for URL $tabUrl"
    }

    private suspend fun evalJs(script: String, tabId: String = _activeTabId.value): String = withContext(Dispatchers.Main) {
        val wv = getOrCreateWebView(tabId)
        val deferred = CompletableDeferred<String>()
        wv.evaluateJavascript(script) { value -> deferred.complete(value ?: "null") }
        runCatching { withTimeout(8_000) { deferred.await() } }.getOrElse { "JS timeout" }
    }

    private fun normalizeTarget(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "kobrix://newtab") return "kobrix://newtab"
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) || trimmed.startsWith("file://", true)) {
            return trimmed
        }
        val localFile = File(workspace.activeDir(), trimmed.trimStart('/'))
        if (localFile.exists() || trimmed.endsWith(".html", true) || trimmed.endsWith(".htm", true)) {
            return "file://${localFile.absolutePath}"
        }
        if (!trimmed.contains(" ") && trimmed.contains(".")) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "https://www.google.com/search?q=$encoded"
    }

    private fun updateTab(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        _tabs.update { list -> list.map { if (it.id == tabId) transform(it) else it } }
    }

    private fun logAction(action: String, detail: String) {
        _actionLogs.update {
            (it + BrowserActionLogItem(id = "${System.nanoTime()}", action = action, detail = detail)).takeLast(60)
        }
    }

    companion object {
        private val AD_BLOCK_PATTERNS = listOf(
            "doubleclick.net",
            "googlesyndication.com",
            "adservice.google.",
            "google-analytics.com/analytics",
            "connect.facebook.net/signals",
            "taboola.com",
            "outbrain.com",
            "adsrvr.org"
        )

        private val SNAPSHOT_JS = """
            (function() {
              try {
                const interactive = [];
                const nodes = document.querySelectorAll('a,button,input,textarea,select,[role="button"],[onclick]');
                let idx = 0;
                for (const el of nodes) {
                  const rect = el.getBoundingClientRect();
                  if (rect.width === 0 && rect.height === 0) continue;
                  const tag = el.tagName.toLowerCase();
                  const txt = (el.innerText || el.value || el.placeholder || el.getAttribute('aria-label') || el.name || '').trim().replace(/\s+/g, ' ').slice(0, 80);
                  let sel = tag;
                  if (el.id) sel = '#' + CSS.escape(el.id);
                  else if (el.name) sel = tag + '[name="' + el.name + '"]';
                  else if (el.getAttribute('data-testid')) sel = '[data-testid="' + el.getAttribute('data-testid') + '"]';
                  el.setAttribute('data-kobrix-ref', String(idx));
                  interactive.push({ ref: idx, tag: tag + (el.type ? ':' + el.type : ''), label: txt || '(unlabeled)', selector: sel });
                  idx++;
                  if (idx >= 55) break;
                }
                const bodyText = (document.body && document.body.innerText ? document.body.innerText : '').replace(/\n{3,}/g, '\n\n').slice(0, 3200);
                return JSON.stringify({ title: document.title || '', url: location.href, items: interactive, text: bodyText });
              } catch (e) {
                return JSON.stringify({ error: String(e) });
              }
            })();
        """.trimIndent()

        private fun buildClickJs(target: String): String {
            val escaped = JSONObject.quote(target)
            return """
                (function() {
                  const t = $escaped;
                  let el = null;
                  if (/^\d+$/.test(t)) {
                    el = document.querySelector('[data-kobrix-ref="' + t + '"]');
                  }
                  if (!el) {
                    try { el = document.querySelector(t); } catch (_) {}
                  }
                  if (!el) {
                    const lower = t.toLowerCase();
                    for (const cand of document.querySelectorAll('a,button,input,select,[role="button"]')) {
                      const label = (cand.innerText || cand.value || cand.getAttribute('aria-label') || '').toLowerCase();
                      if (label.includes(lower)) { el = cand; break; }
                    }
                  }
                  if (!el) return 'Element not found: ' + t;
                  el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  const oldOutline = el.style.outline;
                  el.style.outline = '3px solid #1A73E8';
                  setTimeout(() => { el.style.outline = oldOutline; }, 900);
                  el.click();
                  return 'Clicked ' + (el.tagName || 'el') + ': ' + ((el.innerText || el.value || '').trim().slice(0, 60));
                })();
            """.trimIndent()
        }

        private fun buildTypeJs(target: String, value: String, submit: Boolean): String {
            val escapedTarget = JSONObject.quote(target)
            val escapedVal = JSONObject.quote(value)
            return """
                (function() {
                  const t = $escapedTarget;
                  const val = $escapedVal;
                  let el = null;
                  if (/^\d+$/.test(t)) el = document.querySelector('[data-kobrix-ref="' + t + '"]');
                  if (!el) { try { el = document.querySelector(t); } catch (_) {} }
                  if (!el) {
                    const lower = t.toLowerCase();
                    for (const cand of document.querySelectorAll('input,textarea')) {
                      const hint = (cand.placeholder || cand.name || cand.getAttribute('aria-label') || '').toLowerCase();
                      if (hint.includes(lower)) { el = cand; break; }
                    }
                  }
                  if (!el) return 'Input not found: ' + t;
                  el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  el.focus();
                  const proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                  const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
                  if (setter) setter.call(el, val); else el.value = val;
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                  if ($submit) {
                    if (el.form) el.form.requestSubmit ? el.form.requestSubmit() : el.form.submit();
                    else el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                  }
                  return 'Typed into ' + (el.name || el.placeholder || el.tagName);
                })();
            """.trimIndent()
        }

        private fun buildScrollJs(direction: String): String {
            val dir = direction.lowercase()
            return """
                (function() {
                  const h = window.innerHeight || 720;
                  if ('$dir' === 'top') window.scrollTo({ top: 0, behavior: 'smooth' });
                  else if ('$dir' === 'bottom') window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
                  else if ('$dir' === 'up') window.scrollBy({ top: -Math.round(h * 0.75), behavior: 'smooth' });
                  else window.scrollBy({ top: Math.round(h * 0.75), behavior: 'smooth' });
                  return 'Scrolled $dir (y=' + Math.round(window.scrollY) + '/' + document.body.scrollHeight + ')';
                })();
            """.trimIndent()
        }
    }
}
