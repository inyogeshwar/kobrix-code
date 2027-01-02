package com.kobrix.code.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kobrix.code.core.model.BrowserBookmark
import com.kobrix.code.core.model.BrowserDownloadItem
import com.kobrix.code.core.model.BrowserExtensionItem
import com.kobrix.code.core.model.BrowserHistoryEntry
import com.kobrix.code.core.model.BrowserLoginCredential
import com.kobrix.code.core.model.BrowserTabState
import com.kobrix.code.engine.browser.BrowserController
import com.kobrix.code.ui.theme.LocalKobrixPalette

private enum class ChromeSheetPanel {
    NONE, HISTORY, DOWNLOADS, BOOKMARKS, EXTENSIONS, AI_CONSOLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebPreviewOverlay(
    browserController: BrowserController,
    entryTarget: String,
    savedLogins: List<BrowserLoginCredential>,
    onSaveLogin: (domain: String, username: String, password: String) -> Unit,
    onDeleteLogin: (id: String) -> Unit,
    onClose: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val tabs by browserController.tabs.collectAsState()
    val activeTabId by browserController.activeTabId.collectAsState()
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val isIncognito = activeTab.isIncognito

    val currentUrl by browserController.currentUrl.collectAsState()
    val pageTitle by browserController.pageTitle.collectAsState()
    val isLoading by browserController.isLoading.collectAsState()
    val progress by browserController.loadProgress.collectAsState()
    val isDesktop by browserController.isDesktopMode.collectAsState()
    val aiAccess by browserController.aiAccessEnabled.collectAsState()
    val aiActive by browserController.aiActive.collectAsState()
    val pendingPrompt by browserController.pendingUserPrompt.collectAsState()
    val consoleLogs by browserController.consoleLogs.collectAsState()
    val actionLogs by browserController.actionLogs.collectAsState()
    val history by browserController.history.collectAsState()
    val bookmarks by browserController.bookmarks.collectAsState()
    val downloads by browserController.downloads.collectAsState()
    val extensions by browserController.extensions.collectAsState()
    val extInstallStatus by browserController.extInstallStatus.collectAsState()
    val findStatus by browserController.findStatus.collectAsState()

    val isBookmarked = remember(bookmarks, currentUrl) {
        bookmarks.any { it.url == currentUrl }
    }

    // Chrome Material You 2025/2026 Colors
    val chromeBg = when {
        isIncognito -> Color(0xFF1F2024)
        p.isDark -> Color(0xFF1F2024)
        else -> Color(0xFFFFFFFF)
    }
    val chromeOmnibox = when {
        isIncognito -> Color(0xFF303136)
        p.isDark -> Color(0xFF2B2D33)
        else -> Color(0xFFEDF2FA)
    }
    val chromeInk = if (isIncognito || p.isDark) Color(0xFFE3E3E8) else Color(0xFF1F1F24)
    val chromeSubInk = if (isIncognito || p.isDark) Color(0xFF9AA0A6) else Color(0xFF5F6368)
    val chromeBlue = if (isIncognito || p.isDark) Color(0xFF8AB4F8) else Color(0xFF0B57D0)

    var urlDraft by remember(currentUrl, activeTabId) {
        mutableStateOf(if (currentUrl == "kobrix://newtab") "" else currentUrl)
    }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf(ChromeSheetPanel.NONE) }
    var showVaultDialog by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }

    LaunchedEffect(entryTarget) {
        if (entryTarget.isNotBlank() &&
            entryTarget != "about:blank" &&
            entryTarget != "kobrix://newtab"
        ) {
            browserController.navigateManual(entryTarget)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(chromeBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (showTabSwitcher) {
            ChromeTabSwitcherView(
                tabs = tabs,
                activeTabId = activeTabId,
                chromeBg = chromeBg,
                chromeCard = chromeOmnibox,
                chromeInk = chromeInk,
                chromeSubInk = chromeSubInk,
                chromeBlue = chromeBlue,
                onSelectTab = {
                    browserController.switchTab(it)
                    showTabSwitcher = false
                },
                onCloseTab = { browserController.closeTab(it) },
                onNewTab = { incognito ->
                    browserController.createNewTab("kobrix://newtab", incognito)
                    showTabSwitcher = false
                },
                onDone = { showTabSwitcher = false }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Chrome Material You Top Toolbar
                Surface(color = chromeBg, shadowElevation = 1.dp) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Return to Kobrix Code App button
                            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Back to Kobrix", tint = chromeSubInk, modifier = Modifier.size(20.dp))
                            }

                            // Chrome Home Button
                            IconButton(onClick = { browserController.goHomeNewTab() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Home, contentDescription = "Home", tint = chromeInk, modifier = Modifier.size(20.dp))
                            }

                            // Rounded-Full Material You Omnibox Pill
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                shape = RoundedCornerShape(26.dp),
                                color = chromeOmnibox
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        when {
                                            aiActive -> Icons.Rounded.SmartToy
                                            isIncognito -> Icons.Rounded.VisibilityOff
                                            currentUrl.startsWith("https://") -> Icons.Rounded.Lock
                                            currentUrl == "kobrix://newtab" -> Icons.Rounded.Search
                                            else -> Icons.Rounded.Public
                                        },
                                        contentDescription = null,
                                        tint = if (aiActive) Color(0xFFEA4335) else chromeSubInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (urlDraft.isEmpty()) {
                                            Text(
                                                text = if (isIncognito) "Search in Incognito" else "Search or type URL",
                                                color = chromeSubInk,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = urlDraft,
                                            onValueChange = { urlDraft = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = chromeInk, fontSize = 14.sp),
                                            cursorBrush = SolidColor(chromeBlue),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                            keyboardActions = KeyboardActions(onGo = {
                                                browserController.navigateManual(urlDraft)
                                            }),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (currentUrl != "kobrix://newtab") {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = "Bookmark",
                                            tint = if (isBookmarked) chromeBlue else chromeSubInk,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { browserController.toggleBookmarkCurrent() }
                                        )
                                    }
                                }
                            }

                            // Chrome Square Tab Count Button [ N ]
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(34.dp)
                                    .clickable { showTabSwitcher = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(21.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.8.dp, chromeInk)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (tabs.size > 99) ":D" else tabs.size.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = chromeInk
                                        )
                                    }
                                }
                            }

                            // Chrome Overflow Menu (⋮)
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = chromeInk, modifier = Modifier.size(21.dp))
                                }
                                ChromeOverflowMenu(
                                    expanded = showOverflowMenu,
                                    chromeBg = chromeBg,
                                    chromeCard = chromeOmnibox,
                                    chromeInk = chromeInk,
                                    chromeSubInk = chromeSubInk,
                                    chromeBlue = chromeBlue,
                                    isDesktop = isDesktop,
                                    isBookmarked = isBookmarked,
                                    aiAccess = aiAccess,
                                    extensionsCount = extensions.count { it.enabled },
                                    downloadsCount = downloads.size,
                                    onDismiss = { showOverflowMenu = false },
                                    onForward = { browserController.goForward() },
                                    onBookmark = { browserController.toggleBookmarkCurrent() },
                                    onDownloadPage = { browserController.downloadCurrentPage() },
                                    onDesktopToggle = { browserController.toggleDesktopMode() },
                                    onReload = { browserController.reload() },
                                    onNewTab = { browserController.createNewTab("kobrix://newtab", incognito = false) },
                                    onNewIncognito = { browserController.createNewTab("kobrix://newtab", incognito = true) },
                                    onOpenHistory = { activePanel = ChromeSheetPanel.HISTORY },
                                    onOpenDownloads = { activePanel = ChromeSheetPanel.DOWNLOADS },
                                    onOpenBookmarks = { activePanel = ChromeSheetPanel.BOOKMARKS },
                                    onOpenExtensions = { activePanel = ChromeSheetPanel.EXTENSIONS },
                                    onOpenFindInPage = { showFindBar = true },
                                    onToggleAiAccess = { browserController.setAiAccessEnabled(!aiAccess) },
                                    onOpenVault = { showVaultDialog = true },
                                    onOpenAiConsole = { activePanel = ChromeSheetPanel.AI_CONSOLE }
                                )
                            }
                        }

                        // Find in page bar (when active)
                        AnimatedVisibility(visible = showFindBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(chromeOmnibox)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = findQuery,
                                    onValueChange = {
                                        findQuery = it
                                        browserController.findInPage(it)
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = chromeInk, fontSize = 14.sp),
                                    cursorBrush = SolidColor(chromeBlue),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        if (findQuery.isEmpty()) Text("Find in page", color = chromeSubInk, fontSize = 13.5.sp)
                                        inner()
                                    }
                                )
                                Text(
                                    "${findStatus.first}/${findStatus.second}",
                                    fontSize = 12.sp,
                                    color = chromeSubInk,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                IconButton(onClick = { browserController.findNext(false) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous", tint = chromeInk)
                                }
                                IconButton(onClick = { browserController.findNext(true) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next", tint = chromeInk)
                                }
                                IconButton(onClick = {
                                    showFindBar = false
                                    findQuery = ""
                                    browserController.findInPage("")
                                }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close find", tint = chromeInk)
                                }
                            }
                        }

                        if (isLoading) {
                            LinearProgressIndicator(
                                progress = { (progress / 100f).coerceIn(0.08f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                                color = chromeBlue,
                                trackColor = Color.Transparent
                            )
                        }
                    }
                }

                // AI Controlling Live Strip or ask_user Handoff
                if (aiActive) {
                    Surface(color = chromeBlue.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = chromeBlue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Kobrix AI is interacting with this page…",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = chromeBlue,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Inspector",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = chromeBlue,
                                modifier = Modifier.clickable { activePanel = ChromeSheetPanel.AI_CONSOLE }
                            )
                        }
                    }
                }

                pendingPrompt?.let { promptMsg ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = p.crimsonSoft,
                        border = BorderStroke(1.dp, p.crimsonPrimary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Manual step requested", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = p.crimsonPrimary)
                                Text(promptMsg, fontSize = 12.sp, color = p.textPrimary)
                            }
                            Button(
                                onClick = { browserController.resumeFromUserPrompt() },
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) {
                                Text("Resume AI", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Main Content: Chrome New Tab Page OR Active WebView
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (currentUrl == "kobrix://newtab") {
                        ChromeNewTabPage(
                            isIncognito = isIncognito,
                            chromeBg = chromeBg,
                            chromeCard = chromeOmnibox,
                            chromeInk = chromeInk,
                            chromeSubInk = chromeSubInk,
                            chromeBlue = chromeBlue,
                            bookmarks = bookmarks,
                            downloadsCount = downloads.size,
                            extensionsCount = extensions.count { it.enabled },
                            onNavigate = { browserController.navigateManual(it) },
                            onOpenBookmarks = { activePanel = ChromeSheetPanel.BOOKMARKS },
                            onOpenDownloads = { activePanel = ChromeSheetPanel.DOWNLOADS },
                            onOpenExtensions = { activePanel = ChromeSheetPanel.EXTENSIONS },
                            onOpenHistory = { activePanel = ChromeSheetPanel.HISTORY }
                        )
                    } else {
                        val bgInt = if (isIncognito || p.isDark) 0xFF1F2024.toInt() else 0xFFFFFFFF.toInt()
                        androidx.compose.runtime.key(activeTabId) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().background(chromeBg),
                                factory = {
                                    browserController.getOrCreateWebView(activeTabId).also { wv ->
                                        (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                                        wv.setBackgroundColor(bgInt)
                                    }
                                },
                                update = { wv ->
                                    wv.setBackgroundColor(bgInt)
                                },
                                onRelease = { wv ->
                                    (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Chrome Bottom Sheets (History, Downloads, Bookmarks, Extensions, AI Inspector)
    if (activePanel != ChromeSheetPanel.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activePanel = ChromeSheetPanel.NONE },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = chromeBg,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            when (activePanel) {
                ChromeSheetPanel.HISTORY -> ChromeHistorySheet(
                    history = history,
                    chromeInk = chromeInk,
                    chromeSubInk = chromeSubInk,
                    chromeCard = chromeOmnibox,
                    chromeBlue = chromeBlue,
                    onOpenUrl = {
                        activePanel = ChromeSheetPanel.NONE
                        browserController.navigateManual(it)
                    },
                    onDeleteItem = { browserController.deleteHistoryItem(it) },
                    onClearAll = { browserController.clearHistory() }
                )

                ChromeSheetPanel.DOWNLOADS -> ChromeDownloadsSheet(
                    downloads = downloads,
                    chromeInk = chromeInk,
                    chromeSubInk = chromeSubInk,
                    chromeCard = chromeOmnibox,
                    chromeBlue = chromeBlue,
                    onDownloadCurrentPage = { browserController.downloadCurrentPage() },
                    onOpenFile = { path ->
                        activePanel = ChromeSheetPanel.NONE
                        browserController.navigateManual("file://$path")
                    },
                    onDeleteDownload = { browserController.deleteDownload(it) }
                )

                ChromeSheetPanel.BOOKMARKS -> ChromeBookmarksSheet(
                    bookmarks = bookmarks,
                    chromeInk = chromeInk,
                    chromeSubInk = chromeSubInk,
                    chromeCard = chromeOmnibox,
                    onOpenUrl = {
                        activePanel = ChromeSheetPanel.NONE
                        browserController.navigateManual(it)
                    },
                    onDeleteBookmark = { browserController.deleteBookmark(it) }
                )

                ChromeSheetPanel.EXTENSIONS -> ChromeExtensionsSheet(
                    extensions = extensions,
                    installStatus = extInstallStatus,
                    chromeInk = chromeInk,
                    chromeSubInk = chromeSubInk,
                    chromeCard = chromeOmnibox,
                    chromeBlue = chromeBlue,
                    onToggle = { browserController.toggleExtension(it) },
                    onInstallFromWebStore = { browserController.installChromeExtensionFromWebStore(it) },
                    onInstallFromUri = { browserController.installChromeExtensionFromUri(it) },
                    onAddCustom = { n, d, js -> browserController.addCustomExtension(n, d, js) },
                    onDelete = { browserController.deleteExtension(it) }
                )

                ChromeSheetPanel.AI_CONSOLE -> ChromeAiInspectorSheet(
                    actionLogs = actionLogs,
                    consoleLogs = consoleLogs,
                    chromeInk = chromeInk,
                    chromeSubInk = chromeSubInk,
                    chromeCard = chromeOmnibox,
                    chromeBlue = chromeBlue
                )

                ChromeSheetPanel.NONE -> Unit
            }
        }
    }

    if (showVaultDialog) {
        BrowserVaultDialog(
            savedLogins = savedLogins,
            aiAccess = aiAccess,
            onToggleAiAccess = { browserController.setAiAccessEnabled(it) },
            onSaveLogin = onSaveLogin,
            onDeleteLogin = onDeleteLogin,
            onDismiss = { showVaultDialog = false }
        )
    }
}

@Composable
private fun ChromeOverflowMenu(
    expanded: Boolean,
    chromeBg: Color,
    chromeCard: Color,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeBlue: Color,
    isDesktop: Boolean,
    isBookmarked: Boolean,
    aiAccess: Boolean,
    extensionsCount: Int,
    downloadsCount: Int,
    onDismiss: () -> Unit,
    onForward: () -> Unit,
    onBookmark: () -> Unit,
    onDownloadPage: () -> Unit,
    onDesktopToggle: () -> Unit,
    onReload: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognito: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleAiAccess: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenAiConsole: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = chromeBg,
        modifier = Modifier.width(265.dp)
    ) {
        // Signature Chrome 5-icon Quick Action Bar at Top of Menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { onDismiss(); onForward() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", tint = chromeInk, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { onDismiss(); onBookmark() }, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) chromeBlue else chromeInk,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { onDismiss(); onDownloadPage() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = "Download page", tint = chromeInk, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { onDismiss(); onDesktopToggle() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Computer, contentDescription = "Desktop site", tint = if (isDesktop) chromeBlue else chromeInk, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { onDismiss(); onReload() }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = chromeInk, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = chromeCard)

        ChromeMenuRow("New tab", Icons.Rounded.Add, chromeInk) { onDismiss(); onNewTab() }
        ChromeMenuRow("New Incognito tab", Icons.Rounded.VisibilityOff, chromeInk) { onDismiss(); onNewIncognito() }
        HorizontalDivider(color = chromeCard)
        ChromeMenuRow("History", Icons.Rounded.History, chromeInk) { onDismiss(); onOpenHistory() }
        ChromeMenuRow("Downloads ($downloadsCount)", Icons.Rounded.Download, chromeInk) { onDismiss(); onOpenDownloads() }
        ChromeMenuRow("Bookmarks", Icons.Rounded.BookmarkBorder, chromeInk) { onDismiss(); onOpenBookmarks() }
        ChromeMenuRow("Extensions ($extensionsCount active)", Icons.Rounded.Extension, chromeBlue) { onDismiss(); onOpenExtensions() }
        HorizontalDivider(color = chromeCard)
        ChromeMenuRow("Find in page", Icons.Rounded.FindInPage, chromeInk) { onDismiss(); onOpenFindInPage() }
        ChromeMenuRow(if (isDesktop) "Mobile site" else "Desktop site", Icons.Rounded.Computer, if (isDesktop) chromeBlue else chromeInk) { onDismiss(); onDesktopToggle() }
        ChromeMenuRow(if (aiAccess) "AI Browser Control: ON" else "AI Browser Control: OFF", Icons.Rounded.SmartToy, if (aiAccess) chromeBlue else chromeSubInk) { onDismiss(); onToggleAiAccess() }
        ChromeMenuRow("Passwords & Vault", Icons.Rounded.Key, chromeInk) { onDismiss(); onOpenVault() }
        ChromeMenuRow("AI & Web Console", Icons.Rounded.Terminal, chromeInk) { onDismiss(); onOpenAiConsole() }
    }
}

@Composable
private fun ChromeMenuRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 14.5.sp, color = tint) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
        onClick = onClick
    )
}

@Composable
private fun ChromeNewTabPage(
    isIncognito: Boolean,
    chromeBg: Color,
    chromeCard: Color,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeBlue: Color,
    bookmarks: List<BrowserBookmark>,
    downloadsCount: Int,
    extensionsCount: Int,
    onNavigate: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenHistory: () -> Unit
) {
    var searchDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(chromeBg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            if (isIncognito) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = chromeInk, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(8.dp))
                Text("You've gone Incognito", fontSize = 22.sp, fontWeight = FontWeight.Medium, color = chromeInk)
                Spacer(Modifier.height(6.dp))
                Text(
                    "History and site storage won't be saved for this tab.",
                    fontSize = 13.5.sp,
                    color = chromeSubInk
                )
            } else {
                // Iconic Google Chrome colorful wordmark style
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("K") }
                        withStyle(SpanStyle(color = Color(0xFFEA4335))) { append("o") }
                        withStyle(SpanStyle(color = Color(0xFFFBBC05))) { append("b") }
                        withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("r") }
                        withStyle(SpanStyle(color = Color(0xFF34A853))) { append("i") }
                        withStyle(SpanStyle(color = Color(0xFFEA4335))) { append("x") }
                    },
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
            }
        }

        // Centered Chrome Pill Search Box
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = chromeCard
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = chromeSubInk, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchDraft.isEmpty()) {
                            Text("Search or type web address", fontSize = 15.5.sp, color = chromeSubInk)
                        }
                        BasicTextField(
                            value = searchDraft,
                            onValueChange = { searchDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = chromeInk, fontSize = 15.5.sp),
                            cursorBrush = SolidColor(chromeBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (searchDraft.isNotBlank()) onNavigate(searchDraft)
                            }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 4-Column Chrome Speed Dial Shortcuts
        item {
            val shortcuts = listOf(
                Triple("Local App", "index.html", Icons.Rounded.Code),
                Triple("GitHub", "https://github.com", Icons.Rounded.Public),
                Triple("Google", "https://www.google.com", Icons.Rounded.Search),
                Triple("Godot Docs", "https://docs.godotengine.org", Icons.Rounded.Language)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                shortcuts.forEach { (title, url, icon) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clickable { onNavigate(url) }
                    ) {
                        Surface(
                            modifier = Modifier.size(50.dp),
                            shape = CircleShape,
                            color = chromeCard
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = chromeBlue, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(title, fontSize = 12.sp, color = chromeInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Quick Chrome Hub Pills (History / Downloads / Bookmarks / Extensions)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChromeHubPill("History", Icons.Rounded.History, chromeCard, chromeInk, Modifier.weight(1f), onOpenHistory)
                ChromeHubPill("Downloads ($downloadsCount)", Icons.Rounded.Download, chromeCard, chromeInk, Modifier.weight(1f), onOpenDownloads)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChromeHubPill("Bookmarks (${bookmarks.size})", Icons.Rounded.Bookmark, chromeCard, chromeInk, Modifier.weight(1f), onOpenBookmarks)
                ChromeHubPill("Extensions ($extensionsCount)", Icons.Rounded.Extension, chromeCard, chromeBlue, Modifier.weight(1f), onOpenExtensions)
            }
        }
    }
}

@Composable
private fun ChromeHubPill(
    label: String,
    icon: ImageVector,
    bg: Color,
    ink: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChromeTabSwitcherView(
    tabs: List<BrowserTabState>,
    activeTabId: String,
    chromeBg: Color,
    chromeCard: Color,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeBlue: Color,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(chromeBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = chromeCard,
                modifier = Modifier.clickable { onNewTab(false) }
            ) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = chromeInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("New tab", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = chromeInk)
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = chromeCard,
                modifier = Modifier.clickable { onNewTab(true) }
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = chromeInk, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Incognito", fontSize = 12.5.sp, color = chromeInk)
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDone) {
                Text("Done", color = chromeBlue, fontWeight = FontWeight.Bold)
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(tabs, key = { it.id }) { tab ->
                val active = tab.id == activeTabId
                Surface(
                    modifier = Modifier
                        .height(170.dp)
                        .clickable { onSelectTab(tab.id) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (tab.isIncognito) Color(0xFF2B2D33) else chromeCard,
                    border = BorderStroke(if (active) 2.5.dp else 1.dp, if (active) chromeBlue else chromeSubInk.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(chromeBg.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                when {
                                    tab.isAgent -> Icons.Rounded.SmartToy
                                    tab.isIncognito -> Icons.Rounded.VisibilityOff
                                    else -> Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = if (tab.isAgent) Color(0xFFEA4335) else chromeBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tab.title.ifBlank { if (tab.isAgent) "AI Agent" else "New Tab" },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = chromeInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (tab.isAgent) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFEA4335).copy(alpha = 0.16f),
                                    modifier = Modifier.padding(end = 4.dp)
                                ) {
                                    Text(
                                        text = "AI",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEA4335),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close tab",
                                tint = chromeSubInk,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable { onCloseTab(tab.id) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (tab.url == "kobrix://newtab") "New Tab Page" else tab.url,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = chromeSubInk,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeHistorySheet(
    history: List<BrowserHistoryEntry>,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeCard: Color,
    chromeBlue: Color,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = chromeInk, modifier = Modifier.weight(1f))
            if (history.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text("Clear browsing data", color = chromeBlue, fontSize = 12.5.sp)
                }
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Search history") }, singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth())
        val filtered = history.filter {
            query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)
        }
        if (filtered.isEmpty()) {
            Text("No browsing history yet.", fontSize = 13.5.sp, color = chromeSubInk, modifier = Modifier.padding(vertical = 16.dp))
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { item ->
                    Surface(shape = RoundedCornerShape(16.dp), color = chromeCard, modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(item.url) }) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = chromeInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.url, fontSize = 11.5.sp, color = chromeSubInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = chromeSubInk, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeDownloadsSheet(
    downloads: List<BrowserDownloadItem>,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeCard: Color,
    chromeBlue: Color,
    onDownloadCurrentPage: () -> Unit,
    onOpenFile: (String) -> Unit,
    onDeleteDownload: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Downloads", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = chromeInk, modifier = Modifier.weight(1f))
            TextButton(onClick = onDownloadCurrentPage) {
                Text("Save current page", color = chromeBlue, fontSize = 12.5.sp)
            }
        }
        if (downloads.isEmpty()) {
            Text("Downloaded files and saved offline pages appear here.", fontSize = 13.5.sp, color = chromeSubInk, modifier = Modifier.padding(vertical = 16.dp))
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(downloads, key = { it.id }) { dl ->
                    Surface(shape = RoundedCornerShape(16.dp), color = chromeCard, modifier = Modifier.fillMaxWidth().clickable { onOpenFile(dl.filePath) }) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = chromeBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dl.fileName, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = chromeInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${dl.status} · ${(dl.sizeBytes / 1024).coerceAtLeast(1)} KB", fontSize = 11.5.sp, color = chromeSubInk)
                            }
                            IconButton(onClick = { onDeleteDownload(dl.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = chromeSubInk, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeBookmarksSheet(
    bookmarks: List<BrowserBookmark>,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeCard: Color,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Bookmarks", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = chromeInk)
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(bookmarks, key = { it.id }) { bm ->
                Surface(shape = RoundedCornerShape(16.dp), color = chromeCard, modifier = Modifier.fillMaxWidth().clickable { onOpenUrl(bm.url) }) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFBBC05), modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = chromeInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(bm.url, fontSize = 11.5.sp, color = chromeSubInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = chromeSubInk, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeExtensionsSheet(
    extensions: List<BrowserExtensionItem>,
    installStatus: String?,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeCard: Color,
    chromeBlue: Color,
    onToggle: (String) -> Unit,
    onInstallFromWebStore: (String) -> Unit,
    onInstallFromUri: (Uri) -> Unit,
    onAddCustom: (name: String, desc: String, js: String) -> Unit,
    onDelete: (String) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var cwsUrlOrId by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onInstallFromUri(uri)
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Extensions", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = chromeInk, modifier = Modifier.weight(1f))
            TextButton(onClick = { showAdd = true }) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = chromeBlue, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Userscript", color = chromeBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            "Install Chrome Web Store URLs, .crx / .zip MV3 packages, or custom JS extensions.",
            fontSize = 12.5.sp,
            color = chromeSubInk
        )

        // Chrome Web Store URL / ID Installer + .crx/.zip Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = cwsUrlOrId,
                onValueChange = { cwsUrlOrId = it },
                placeholder = { Text("Chrome Web Store URL or ID", fontSize = 12.5.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (cwsUrlOrId.isNotBlank()) {
                        onInstallFromWebStore(cwsUrlOrId.trim())
                        cwsUrlOrId = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = chromeBlue)
            ) {
                Text("Get", color = Color.White, fontSize = 12.5.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { filePickerLauncher.launch(arrayOf("*/*")) }) {
                Text("Install .crx / .zip / .user.js from phone", color = chromeBlue, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (!installStatus.isNullOrBlank()) {
            Text(installStatus, fontSize = 12.sp, color = chromeBlue, fontWeight = FontWeight.Medium)
        }
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(extensions, key = { it.id }) { ext ->
                Surface(shape = RoundedCornerShape(18.dp), color = chromeCard, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = chromeBlue.copy(alpha = 0.14f), modifier = Modifier.size(38.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (ext.id == "ext-adshield") Icons.Rounded.Shield else Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = chromeBlue,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ext.name} v${ext.version}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = chromeInk)
                            Text(ext.description, fontSize = 12.sp, color = chromeSubInk)
                        }
                        if (!ext.isBuiltIn) {
                            IconButton(onClick = { onDelete(ext.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = chromeSubInk, modifier = Modifier.size(16.dp))
                            }
                        }
                        Switch(checked = ext.enabled, onCheckedChange = { onToggle(ext.id) })
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var script by remember { mutableStateOf("document.body.style.fontFamily = 'sans-serif';") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Custom JS Extension") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Extension Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(value = script, onValueChange = { script = it }, label = { Text("JavaScript Code") }, maxLines = 4)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && script.isNotBlank()) onAddCustom(name, desc, script)
                    showAdd = false
                }) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ChromeAiInspectorSheet(
    actionLogs: List<com.kobrix.code.engine.browser.BrowserActionLogItem>,
    consoleLogs: List<String>,
    chromeInk: Color,
    chromeSubInk: Color,
    chromeCard: Color,
    chromeBlue: Color
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI & DevTools Inspector", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = chromeInk)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("AI Actions (${actionLogs.size})", "Web Console (${consoleLogs.size})").forEachIndexed { idx, label ->
                Surface(
                    shape = CircleShape,
                    color = if (tab == idx) chromeBlue else chromeCard,
                    modifier = Modifier.clickable { tab = idx }
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        color = if (tab == idx) Color.White else chromeInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tab == 0) {
                items(actionLogs.reversed(), key = { it.id }) { item ->
                    Surface(shape = RoundedCornerShape(12.dp), color = chromeCard, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "[${item.action}] ${item.detail}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            color = chromeInk,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            } else {
                items(consoleLogs.reversed()) { log ->
                    Text(log, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = chromeSubInk)
                }
            }
        }
    }
}

@Composable
fun BrowserVaultDialog(
    savedLogins: List<BrowserLoginCredential>,
    aiAccess: Boolean,
    onToggleAiAccess: (Boolean) -> Unit,
    onSaveLogin: (domain: String, username: String, password: String) -> Unit,
    onDeleteLogin: (id: String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var domain by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.cardBg,
        title = { Text("Passwords & AI Vault", fontWeight = FontWeight.Bold, color = p.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow AI Browser Control", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.textPrimary)
                        Text("Allows agent to run `browser` open/click/type", fontSize = 11.5.sp, color = p.textMuted)
                    }
                    Switch(checked = aiAccess, onCheckedChange = onToggleAiAccess)
                }
                Text(
                    "Saved logins stay AES-256 encrypted on-device. AI uses {{saved_password}} without seeing secrets.",
                    fontSize = 11.5.sp,
                    color = p.textSecondary
                )
                savedLogins.forEach { item ->
                    Surface(shape = RoundedCornerShape(12.dp), color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.domain, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.textPrimary)
                                Text("${item.username} · ••••••••", fontSize = 11.5.sp, color = p.textMuted)
                            }
                            IconButton(onClick = { onDeleteLogin(item.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Site domain (e.g. github.com)") }, singleLine = true)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (domain.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                    onSaveLogin(domain.trim(), username.trim(), password)
                }
                onDismiss()
            }) {
                Text("Save & Done", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = p.textSecondary) }
        }
    )
}
