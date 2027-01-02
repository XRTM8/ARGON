package com.argon.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.argon.core.bridge.ArgonEngineBridge
import com.argon.core.bridge.FakeArgonEngineBridge
import com.argon.core.bridge.FakeBridgePreset
import com.argon.core.bridge.RealArgonEngineBridge
import com.argon.core.bridge.UniffiEngineAdapter
import java.io.File
import java.net.InetAddress
import com.argon.core.i18n.argonStrings
import com.argon.core.model.AppLanguage
import com.argon.core.model.AppThemeMode
import com.argon.core.model.DownloadStatus
import com.argon.core.model.HistoryEntry
import com.argon.core.model.MainTab
import java.awt.Desktop
import java.net.URI
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.argon.core.state.ArgonAppStore
import com.argon.ui.browser.BrowserScreen
import com.argon.ui.components.ArgonAppShell
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.components.CommandPalette
import com.argon.ui.components.CommandPaletteItem
import com.argon.ui.downloads.DownloadsScreen
import com.argon.ui.flow.FlowScreen
import com.argon.ui.history.HistoryScreen
import com.argon.ui.settings.SettingsScreen
import java.awt.FileDialog
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.security.SecureRandom
import com.argon.ui.theme.ArgonBackground
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSidebar
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import com.argon.ui.theme.ArgonTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.awt.Color as AwtColor
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.system.exitProcess

private fun logDesktop(message: String) {
    runCatching {
        val logFile = DesktopPlatformAdapter.appDataDir().resolve("kmp-desktop.log")
        Files.createDirectories(logFile.parent)
        val line = "[${java.time.Instant.now()}] $message${System.lineSeparator()}"
        Files.writeString(
            logFile,
            line,
            StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,
            StandardOpenOption.APPEND,
        )
    }
    System.err.println("[ARGON] $message")
}

internal fun buildHeadersJson(payload: BrowserDownloadPayload): String? {
    val merged = linkedMapOf<String, String>()
    payload.headers?.forEach { (k, v) ->
        if (k.isNotBlank() && v.isNotBlank()) merged[k] = v
    }
    val ref = payload.referer?.trim()
    if (!ref.isNullOrBlank() && merged.keys.none { it.equals("Referer", ignoreCase = true) }) {
        merged["Referer"] = ref
    }
    return if (merged.isEmpty()) null else Json.encodeToString(merged)
}

fun main(args: Array<String>) {
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        val stack = throwable.stackTraceToString()
        logDesktop("UNCAUGHT on thread '${thread.name}': $stack")
    }

    val focusCallback = AtomicReference<(() -> Unit)?>(null)
    val deepLinkCallback = AtomicReference<((String) -> Unit)?>(null)

    val singleInstance = SingleInstance(
        onSecondInstance = { forwarded ->
            focusCallback.get()?.invoke()
            forwarded.firstOrNull { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("magnet:") }
                ?.let { url -> deepLinkCallback.get()?.invoke(url) }
        }
    )

    if (!singleInstance.tryAcquire(args.toList())) {
        exitProcess(0)
    }

    val initialSettings = DesktopStatePersistence.loadSettings()
    val initialHistory = DesktopStatePersistence.loadHistory()
    val bridgeToken = DesktopPlatformAdapter.loadOrCreateBridgeToken()

    var engineReady = false
    var engineStartupError: String? = null
    val realBridgeRef = AtomicReference<RealArgonEngineBridge?>(null)

    val engineBridge: ArgonEngineBridge = runCatching {
        val candidates = UniffiEngineAdapter.configureNativeLibraryPath()
        logDesktop("Configured JNA paths: ${candidates.joinToString("; ")}")
        val appData = DesktopPlatformAdapter.appDataDir().toFile()
        val configuredDir = initialSettings.downloadDirectory.trim().takeIf { it.isNotBlank() }
        val downloads = if (configuredDir != null && File(configuredDir).isAbsolute) {
            File(configuredDir)
        } else {
            File(System.getProperty("user.home"), configuredDir ?: "Downloads/ARGON")
        }
        val deviceName = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("ARGON Desktop")
        val adapter = UniffiEngineAdapter(
            stateDir = File(appData, "state"),
            downloadDir = downloads,
            flowStorageDir = File(appData, "flow"),
            flowReceiveDir = File(downloads, "Flow"),
            deviceName = deviceName,
            onDownloadsChanged = { realBridgeRef.get()?.refreshAllSync() },
            onFlowChanged = { realBridgeRef.get()?.refreshAllSync() },
        )
        RealArgonEngineBridge(adapter).also {
            realBridgeRef.set(it)
            engineReady = true
            logDesktop("Loaded real Rust UniFFI engine successfully (downloadDir=${downloads.absolutePath}).")
        }
    }.getOrElse { err ->
        engineStartupError = "${err::class.simpleName}: ${err.message}"
        logDesktop("FATAL: Failed to load real Rust engine: $engineStartupError")
        FakeArgonEngineBridge(preset = FakeBridgePreset.EMPTY)
    }

    val appStore = ArgonAppStore(
        bridge = engineBridge,
        initialSettings = initialSettings,
        initialHistory = initialHistory,
    )
    if (engineStartupError != null) {
        val msg = if (initialSettings.language == AppLanguage.AR) {
            "تعذّر تحميل محرك Rust ($engineStartupError). التفاصيل في kmp-desktop.log"
        } else {
            "Failed to load Rust engine ($engineStartupError). See kmp-desktop.log"
        }
        appStore.postNotice(msg, isError = true)
    }

    val handoffs = ConcurrentHashMap<String, BridgeAddResult>()

    val bridgeServer = BrowserBridgeServer(
        expectedToken = { bridgeToken },
        handler = object : BrowserBridgeHandler {
            override fun onAddDownload(payload: BrowserDownloadPayload): Result<BridgeAddResult> {
                val segments = appStore.settings.settings.value.defaultSegments
                val headersJson = buildHeadersJson(payload)
                val result = runBlocking {
                    appStore.downloads.addDownload(
                        url = payload.url,
                        filename = payload.filename,
                        segments = segments,
                        headersJson = headersJson,
                    )
                }
                return result.map { taskId ->
                    val addResult = BridgeAddResult(
                        taskId = taskId,
                        awaitingBrowserCommit = payload.requestId != null,
                    )
                    payload.requestId?.takeIf { it.isNotBlank() }?.let { reqId ->
                        handoffs[reqId] = addResult
                    }
                    appStore.postNotice("Captured from browser: ${payload.filename ?: payload.url}")
                    addResult
                }
            }

            override fun onHandoff(requestId: String, action: String): Result<BridgeAddResult?> {
                return when (action) {
                    "status" -> Result.success(handoffs[requestId])
                    "commit" -> {
                        val existing = handoffs[requestId]
                        if (existing == null) {
                            Result.success(null)
                        } else {
                            val committed = existing.copy(awaitingBrowserCommit = false)
                            handoffs[requestId] = committed
                            Result.success(committed)
                        }
                    }
                    "abort" -> {
                        val removed = handoffs.remove(requestId)
                        if (removed != null) {
                            runBlocking { appStore.downloads.delete(removed.taskId, removeFile = false) }
                        }
                        Result.success(null)
                    }
                    else -> Result.success(null)
                }
            }
        }
    )

    runCatching { bridgeServer.start() }
        .onSuccess { port -> logDesktop("Browser bridge listening on http://127.0.0.1:$port") }
        .onFailure { err -> logDesktop("Browser bridge failed to bind port 41523: ${err.message}") }
    runCatching { NativeMessagingHost.register() }

    val startMinimized = args.any { it == "--minimized" }

    application {
        val scope = rememberCoroutineScope()
        val windowState = rememberWindowState(
            width = 1280.dp,
            height = 800.dp,
            position = WindowPosition.Aligned(Alignment.Center)
        )
        var windowVisible by remember { mutableStateOf(!startMinimized) }

        val bringToFront: () -> Unit = {
            windowVisible = true
            windowState.isMinimized = false
        }

        focusCallback.set(bringToFront)
        deepLinkCallback.set { url ->
            scope.launch {
                appStore.downloads.addDownload(url)
                appStore.postNotice("Added link: $url")
            }
        }

        val trayController = remember {
            TrayController(
                isArabic = { appStore.settings.settings.value.language == AppLanguage.AR },
                onShow = bringToFront,
                onPauseAll = {
                    scope.launch {
                        appStore.downloads.snapshot.value.tasks.forEach { task ->
                            appStore.downloads.pause(task.id)
                        }
                    }
                },
                onResumeAll = {
                    scope.launch {
                        appStore.downloads.snapshot.value.tasks.forEach { task ->
                            appStore.downloads.resume(task.id)
                        }
                    }
                },
                onQuit = {
                    bridgeServer.stop()
                    realBridgeRef.get()?.close()
                    singleInstance.close()
                    exitApplication()
                }
            )
        }

        val clipboardWatcher = remember {
            ClipboardWatcher(
                isEnabled = { appStore.settings.settings.value.clipboardWatcherEnabled },
                onUrlDetected = { detectedUrl ->
                    appStore.postNotice("Clipboard URL detected: $detectedUrl")
                }
            )
        }

        val trayInstalled = remember { AtomicBoolean(false) }

        DisposableEffect(Unit) {
            trayInstalled.set(trayController.install())
            clipboardWatcher.start(scope)
            onDispose {
                clipboardWatcher.close()
                trayController.close()
                bridgeServer.close()
                realBridgeRef.get()?.close()
                singleInstance.close()
            }
        }

        val handleWindowClose: () -> Unit = {
            if (trayInstalled.get()) {
                windowVisible = false
            } else {
                bridgeServer.stop()
                realBridgeRef.get()?.close()
                singleInstance.close()
                exitApplication()
            }
        }

        Window(
            visible = windowVisible,
            onCloseRequest = handleWindowClose,
            title = "ARGON",
            undecorated = true,
            transparent = false,
            state = windowState,
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.isCtrlPressed || event.isMetaPressed) &&
                    event.key == Key.K
                ) {
                    appStore.setCommandPaletteOpen(!appStore.commandPaletteOpen.value)
                    true
                } else {
                    false
                }
            }
        ) {
            // Paint window background #050505 immediately to prevent white flash on first frame.
            LaunchedEffect(window) {
                window.background = AwtColor(0x05, 0x05, 0x05)
                window.contentPane.background = AwtColor(0x05, 0x05, 0x05)
            }

            DesktopRootContent(
                appStore = appStore,
                bridgeServer = bridgeServer,
                initialBridgeToken = bridgeToken,
                engineReady = engineReady,
                realBridge = realBridgeRef.get(),
                isMaximized = windowState.placement == WindowPlacement.Maximized,
                onMinimize = { windowState.isMinimized = true },
                onToggleMaximize = {
                    windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                        WindowPlacement.Floating
                    } else {
                        WindowPlacement.Maximized
                    }
                },
                onClose = handleWindowClose,
            )
        }
    }
}

@Composable
private fun WindowScope.DesktopRootContent(
    appStore: ArgonAppStore,
    bridgeServer: BrowserBridgeServer,
    initialBridgeToken: String,
    engineReady: Boolean,
    realBridge: RealArgonEngineBridge?,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settings by appStore.settings.settings.collectAsState()
    val dlSnap by appStore.downloads.snapshot.collectAsState()
    val dlFilter by appStore.downloads.filter.collectAsState()
    val dlSearch by appStore.downloads.searchQuery.collectAsState()
    val selectedTaskId by appStore.downloads.selectedTaskId.collectAsState()
    val flowSnap by appStore.flow.snapshot.collectAsState()
    val hiddenFlowIds by appStore.flow.hiddenTransferIds.collectAsState()
    val selectedFlowIds by appStore.flow.selectedTransferIds.collectAsState()
    val historyEntries by appStore.history.entries.collectAsState()
    val historyCategory by appStore.history.categoryFilter.collectAsState()
    val historySearch by appStore.history.searchQuery.collectAsState()
    val activeTab by appStore.activeTab.collectAsState()
    val paletteOpen by appStore.commandPaletteOpen.collectAsState()
    val statusNotice by appStore.statusNotice.collectAsState()

    var bridgeRunning by remember { mutableStateOf(bridgeServer.isRunning) }
    var bridgePort by remember { mutableStateOf(bridgeServer.boundPort) }
    var bridgeToken by remember { mutableStateOf(initialBridgeToken) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var lastCheckedLabel by remember { mutableStateOf("--") }

    // Persist settings whenever they change.
    LaunchedEffect(settings) {
        DesktopStatePersistence.saveSettings(settings)
    }

    // Automatically record completed downloads in history and persist to disk.
    LaunchedEffect(dlSnap.tasks) {
        val completed = dlSnap.tasks.filter { it.status == DownloadStatus.COMPLETED }
        if (completed.isNotEmpty()) {
            val existingIds = appStore.history.entries.value.map { it.taskId }.toSet()
            var added = false
            completed.forEach { task ->
                if (task.id !in existingIds) {
                    appStore.history.addEntry(
                        HistoryEntry(
                            id = "hist_${task.id}",
                            taskId = task.id,
                            filename = task.filename,
                            url = task.url,
                            category = task.category,
                            totalBytes = task.totalBytes,
                            completedAtEpochMs = System.currentTimeMillis(),
                            status = task.status,
                            savePath = task.savePath,
                        )
                    )
                    added = true
                }
            }
            if (added) {
                DesktopStatePersistence.saveHistory(appStore.history.entries.value)
            }
        }
    }

    // Persist history removals / clears.
    LaunchedEffect(historyEntries) {
        DesktopStatePersistence.saveHistory(historyEntries)
    }

    val visibleFlowTransfers = remember(flowSnap.transfers, hiddenFlowIds) {
        appStore.flow.visibleTransfers(flowSnap.transfers, hiddenFlowIds)
    }

    val isArabic = settings.language == AppLanguage.AR
    val fallbackError = if (isArabic) "حدث خطأ غير معروف" else "Unknown error"
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val strings = remember(settings.language) { argonStrings(settings.language) }

    val speedHistory = remember { mutableStateListOf<Double>() }
    LaunchedEffect(dlSnap.stats.totalSpeedBytesPerSec) {
        speedHistory.add(dlSnap.stats.totalSpeedBytesPerSec)
        if (speedHistory.size > 24) {
            speedHistory.removeAt(0)
        }
    }

    val readClipboardText: () -> String = {
        runCatching {
            val cb = Toolkit.getDefaultToolkit().systemClipboard
            if (cb.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                (cb.getData(DataFlavor.stringFlavor) as? String).orEmpty()
            } else {
                ""
            }
        }.getOrDefault("")
    }

    val copyClipboardText: (String) -> Unit = { text ->
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
    }

    ArgonTheme(isDark = isDark, isCompact = false, isArabic = isArabic) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ArgonBackground)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                FramelessTitleBar(
                    isMaximized = isMaximized,
                    onMinimize = onMinimize,
                    onToggleMaximize = onToggleMaximize,
                    onClose = onClose,
                )

                ArgonAppShell(
                    currentTab = activeTab,
                    onSelectTab = appStore::selectTab,
                    strings = strings,
                    isArabic = isArabic,
                    taskCount = dlSnap.tasks.size,
                    activeCount = dlSnap.stats.activeCount,
                    totalSpeedBytesPerSec = dlSnap.stats.totalSpeedBytesPerSec,
                    speedHistory = speedHistory.toList(),
                    speedLimitBytesPerSec = settings.speedLimitBytesPerSec,
                    engineReady = engineReady,
                    flowBadgeCount = flowSnap.incomingRequests.size,
                    statusNotice = statusNotice,
                    onDismissNotice = appStore::dismissNotice,
                    onApplySpeedLimit = { limit ->
                        appStore.settings.setSpeedLimit(limit)
                        scope.launch { appStore.downloads.setSpeedLimit(limit) }
                    },
                    onOpenCommandPalette = { appStore.setCommandPaletteOpen(true) },
                    modifier = Modifier.weight(1f),
                ) {
                    when (activeTab) {
                        MainTab.DOWNLOADS -> DownloadsScreen(
                            tasks = dlSnap.tasks,
                            stats = dlSnap.stats,
                            flowSnapshot = flowSnap,
                            visibleFlowTransfers = visibleFlowTransfers,
                            selectedFlowIds = selectedFlowIds,
                            filter = dlFilter,
                            searchQuery = dlSearch,
                            selectedTaskId = selectedTaskId,
                            globalSpeedLimitBytesPerSec = settings.speedLimitBytesPerSec,
                            strings = strings,
                            isArabic = isArabic,
                            isExpanded = true,
                            onFilterChange = appStore.downloads::setFilter,
                            onSearchChange = appStore.downloads::setSearchQuery,
                            onSelectTask = appStore.downloads::selectTask,
                            onAddDownload = { url, segments, expectedSha256 ->
                                scope.launch {
                                    appStore.downloads.addDownload(url, null, segments, expectedSha256)
                                        .onFailure { err ->
                                            appStore.postNotice(err.message ?: fallbackError, isError = true)
                                        }
                                }
                            },
                            onPasteFromClipboard = readClipboardText,
                            onPauseTask = { id -> scope.launch { appStore.downloads.pause(id) } },
                            onResumeTask = { id -> scope.launch { appStore.downloads.resume(id) } },
                            onRetryTask = { id -> scope.launch { appStore.downloads.retry(id) } },
                            onDeleteTask = { id -> scope.launch { appStore.downloads.delete(id) } },
                            onClearCompleted = { scope.launch { appStore.downloads.clearCompleted() } },
                            onToggleFlowTransferSelect = appStore.flow::toggleTransferSelection,
                            onRemoveSelectedFlowTransfers = appStore.flow::removeSelectedTransfers,
                            onClearFinishedFlowTransfers = appStore.flow::clearFinishedTransfers,
                            onCancelFlowTransfer = { id -> scope.launch { appStore.flow.cancelTransfer(id) } },
                            onOpenFlowTab = { appStore.selectTab(MainTab.FLOW) },
                            onOpenFile = { path ->
                                DesktopPlatformAdapter.openFile(path, listOf(settings.downloadDirectory))
                                    .onFailure { err -> appStore.postNotice(err.message ?: path, isError = true) }
                            },
                        )

                        MainTab.FLOW -> FlowScreen(
                            snapshot = flowSnap,
                            visibleTransfers = visibleFlowTransfers,
                            selectedTransferIds = selectedFlowIds,
                            strings = strings,
                            isArabic = isArabic,
                            isExpanded = true,
                            onToggleEnabled = { enabled ->
                                scope.launch {
                                    appStore.flow.setEnabled(enabled)
                                        .onFailure { err -> appStore.postNotice(err.message ?: fallbackError, isError = true) }
                                }
                            },
                            onPairPeer = { id -> scope.launch { appStore.flow.pairPeer(id) } },
                            onRevokePeer = { id -> scope.launch { appStore.flow.revokePeer(id) } },
                            onSendFiles = { peerId ->
                                runCatching {
                                    val dialog = FileDialog(window as? java.awt.Frame, if (isArabic) "اختر ملفات للإرسال" else "Select files to send", FileDialog.LOAD).apply {
                                        isMultipleMode = true
                                        isVisible = true
                                    }
                                    val paths = dialog.files?.map { it.absolutePath }.orEmpty()
                                    if (paths.isNotEmpty()) {
                                        scope.launch {
                                            appStore.flow.sendFiles(peerId, paths)
                                                .onFailure { err -> appStore.postNotice(err.message ?: fallbackError, isError = true) }
                                        }
                                    }
                                }.onFailure { err ->
                                    logDesktop("FileDialog failed: ${err.message}")
                                    appStore.postNotice(err.message ?: fallbackError, isError = true)
                                }
                            },
                            onSendText = { peerId, text ->
                                scope.launch { appStore.flow.sendText(peerId, text) }
                            },
                            onConfirmPairing = { id, accept ->
                                scope.launch { appStore.flow.confirmPairing(id, accept) }
                            },
                            onToggleTransferSelect = appStore.flow::toggleTransferSelection,
                            onRemoveSelectedTransfers = appStore.flow::removeSelectedTransfers,
                            onClearFinishedTransfers = appStore.flow::clearFinishedTransfers,
                            onCancelTransfer = { id -> scope.launch { appStore.flow.cancelTransfer(id) } },
                        )

                        MainTab.HISTORY -> HistoryScreen(
                            entries = historyEntries,
                            categoryFilter = historyCategory,
                            searchQuery = historySearch,
                            strings = strings,
                            isArabic = isArabic,
                            isExpanded = true,
                            onCategoryFilterChange = appStore.history::setCategoryFilter,
                            onSearchChange = appStore.history::setSearchQuery,
                            onOpenEntry = { entry ->
                                if (entry.savePath.isNotBlank()) {
                                    DesktopPlatformAdapter.openFile(entry.savePath, listOf(settings.downloadDirectory))
                                }
                            },
                            onRemoveEntry = appStore.history::removeEntry,
                            onClearAll = appStore.history::clearAll,
                        )

                        MainTab.BROWSER -> BrowserScreen(
                            bridgeRunning = bridgeRunning,
                            bridgeAddress = "http://127.0.0.1:$bridgePort",
                            bridgeToken = bridgeToken,
                            strings = strings,
                            isArabic = isArabic,
                            isExpanded = true,
                            onRestartBridge = {
                                runCatching {
                                    bridgeServer.stop()
                                    bridgePort = bridgeServer.start()
                                    bridgeRunning = bridgeServer.isRunning
                                    appStore.postNotice(if (isArabic) "تمت إعادة تشغيل جسر المتصفح." else "Browser bridge restarted.")
                                }.onFailure { err ->
                                    bridgeRunning = bridgeServer.isRunning
                                    appStore.postNotice(
                                        if (isArabic) "تعذّر تشغيل المنفذ $bridgePort (ربما مستخدم من نسخة أخرى)."
                                        else "Could not bind port $bridgePort: ${err.message}",
                                        isError = true,
                                    )
                                }
                            },
                            onCopyToken = {
                                copyClipboardText(bridgeToken)
                                appStore.postNotice(if (isArabic) "تم نسخ رمز الربط." else "Bridge token copied.")
                            },
                            onRegenerateToken = {
                                val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
                                val next = "br" + bytes.joinToString("") { "%02x".format(it) }
                                val tokenFile = DesktopPlatformAdapter.appDataDir().resolve("downloader-v2").resolve("bridge-token.txt")
                                runCatching { DesktopPlatformAdapter.writeFileAtomic(tokenFile, next.toByteArray(Charsets.UTF_8)) }
                                bridgeToken = next
                                copyClipboardText(next)
                                appStore.postNotice(if (isArabic) "تم تجديد ونسخ رمز الربط." else "Bridge token regenerated and copied.")
                            },
                            onOpenExtensionFolder = {
                                val extDir = listOf(File("browser-extension"), File("../browser-extension")).firstOrNull { it.isDirectory }
                                if (extDir != null) {
                                    DesktopPlatformAdapter.revealInFolder(extDir.absolutePath, listOf(extDir.parentFile?.absolutePath ?: extDir.absolutePath))
                                } else {
                                    appStore.postNotice(if (isArabic) "مجلد browser-extension غير موجود هنا." else "browser-extension folder not found.", isError = true)
                                }
                            },
                            onRepairIntegration = {
                                val keys = NativeMessagingHost.register()
                                appStore.postNotice(
                                    if (keys.isNotEmpty()) {
                                        if (isArabic) "تم تسجيل Native Messaging بنجاح (${keys.size})."
                                        else "Registered native messaging host (${keys.size})."
                                    } else {
                                        if (isArabic) "تم تحديث ملفات البيان." else "Manifest files updated."
                                    }
                                )
                            },
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            strings = strings,
                            isArabic = isArabic,
                            isExpanded = true,
                            currentVersion = "4.0.2",
                            isCheckingUpdates = isCheckingUpdates,
                            lastCheckedLabel = lastCheckedLabel,
                            onUpdateSettings = { transform ->
                                val prev = appStore.settings.settings.value
                                appStore.settings.update(transform)
                                val next = appStore.settings.settings.value
                                if (next.speedLimitBytesPerSec != prev.speedLimitBytesPerSec ||
                                    next.downloadDirectory != prev.downloadDirectory ||
                                    next.maxConcurrentDownloads != prev.maxConcurrentDownloads
                                ) {
                                    scope.launch {
                                        if (realBridge != null) {
                                            realBridge.syncEngineSettings(
                                                downloadDirectory = next.downloadDirectory,
                                                maxConcurrentDownloads = next.maxConcurrentDownloads,
                                                globalSpeedLimitBytes = next.speedLimitBytesPerSec,
                                            )
                                        } else {
                                            appStore.downloads.setSpeedLimit(next.speedLimitBytesPerSec)
                                        }
                                    }
                                }
                                if (next.autostartEnabled != prev.autostartEnabled) {
                                    DesktopPlatformAdapter.syncWindowsAutostart(next.autostartEnabled)
                                }
                            },
                            onCheckUpdates = {
                                if (!isCheckingUpdates) {
                                    isCheckingUpdates = true
                                    scope.launch {
                                        try {
                                            val timeNow = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                                            DesktopUpdateChecker.checkLatest("4.0.2").fold(
                                                onSuccess = { res ->
                                                    lastCheckedLabel = timeNow
                                                    if (res.updateAvailable) {
                                                        appStore.postNotice(
                                                            if (isArabic) "يتوفر تحديث جديد: v${res.latestVersion}"
                                                            else "Update available: v${res.latestVersion}"
                                                        )
                                                        runCatching {
                                                            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                                                                Desktop.getDesktop().browse(URI(res.releaseUrl))
                                                            }
                                                        }
                                                    } else {
                                                        appStore.postNotice(
                                                            if (isArabic) "أنت على أحدث إصدار (v${res.currentVersion})."
                                                            else "You are on the latest version (v${res.currentVersion})."
                                                        )
                                                    }
                                                },
                                                onFailure = { err ->
                                                    lastCheckedLabel = timeNow
                                                    logDesktop("Update check failed: ${err.stackTraceToString()}")
                                                    appStore.postNotice(
                                                        if (isArabic) "تعذّر فحص التحديثات: ${err.message}"
                                                        else "Update check failed: ${err.message}",
                                                        isError = true,
                                                    )
                                                }
                                            )
                                        } catch (t: Throwable) {
                                            logDesktop("Update check fatal error: ${t.stackTraceToString()}")
                                            appStore.postNotice(
                                                if (isArabic) "خطأ أثناء فحص التحديثات: ${t.message}"
                                                else "Update check error: ${t.message}",
                                                isError = true,
                                            )
                                        } finally {
                                            isCheckingUpdates = false
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (paletteOpen) {
                val navGroup = if (isArabic) "التنقل" else "Navigation"
                val prefGroup = if (isArabic) "التفضيلات" else "Preferences"
                val commands = remember(activeTab, isArabic, isDark) {
                    listOf(
                        CommandPaletteItem(
                            id = "tab-downloads",
                            group = navGroup,
                            label = strings.tabDownloads,
                            icon = Icons.Default.Download,
                            shortcut = "1",
                            onExecute = { appStore.selectTab(MainTab.DOWNLOADS) }
                        ),
                        CommandPaletteItem(
                            id = "tab-flow",
                            group = navGroup,
                            label = strings.tabFlow,
                            icon = Icons.Default.Share,
                            shortcut = "2",
                            onExecute = { appStore.selectTab(MainTab.FLOW) }
                        ),
                        CommandPaletteItem(
                            id = "tab-history",
                            group = navGroup,
                            label = strings.tabHistory,
                            icon = Icons.Default.History,
                            shortcut = "3",
                            onExecute = { appStore.selectTab(MainTab.HISTORY) }
                        ),
                        CommandPaletteItem(
                            id = "tab-browser",
                            group = navGroup,
                            label = strings.tabBrowser,
                            icon = Icons.Default.Extension,
                            shortcut = "4",
                            onExecute = { appStore.selectTab(MainTab.BROWSER) }
                        ),
                        CommandPaletteItem(
                            id = "tab-settings",
                            group = navGroup,
                            label = strings.tabSettings,
                            icon = Icons.Default.Settings,
                            shortcut = "5",
                            onExecute = { appStore.selectTab(MainTab.SETTINGS) }
                        ),
                        CommandPaletteItem(
                            id = "toggle-lang",
                            group = prefGroup,
                            label = if (isArabic) "Switch to English" else "التبديل إلى العربية",
                            icon = Icons.Default.Language,
                            onExecute = {
                                appStore.settings.setLanguage(if (isArabic) AppLanguage.EN else AppLanguage.AR)
                            }
                        ),
                        CommandPaletteItem(
                            id = "toggle-theme",
                            group = prefGroup,
                            label = if (isDark) {
                                if (isArabic) "الوضع الفاتح" else "Light theme"
                            } else {
                                if (isArabic) "الوضع الداكن" else "Dark theme"
                            },
                            icon = Icons.Default.Contrast,
                            onExecute = {
                                appStore.settings.setThemeMode(if (isDark) AppThemeMode.LIGHT else AppThemeMode.DARK)
                            }
                        )
                    )
                }
                CommandPalette(
                    open = true,
                    items = commands,
                    strings = strings,
                    isArabic = isArabic,
                    onDismiss = { appStore.setCommandPaletteOpen(false) },
                )
            }
        }
    }
}

@Composable
private fun WindowScope.FramelessTitleBar(
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    WindowDraggableArea(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(ArgonSidebar)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ArgonLtrText(
                text = "ARGON",
                color = ArgonMuted,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                ),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TitleBarButton(
                    icon = Icons.Default.Remove,
                    contentDescription = "Minimize",
                    hoverTint = ArgonText,
                    hoverBg = ArgonSurface,
                    onClick = onMinimize,
                )
                TitleBarButton(
                    icon = Icons.Default.CropSquare,
                    contentDescription = if (isMaximized) "Restore" else "Maximize",
                    hoverTint = ArgonText,
                    hoverBg = ArgonSurface,
                    onClick = onToggleMaximize,
                )
                TitleBarButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    hoverTint = Color.White,
                    hoverBg = ArgonDanger,
                    onClick = onClose,
                )
            }
        }
    }
}

@Composable
private fun TitleBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    hoverTint: Color,
    hoverBg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 36.dp, height = 24.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ArgonMuted,
            modifier = Modifier.size(14.dp),
        )
    }
}
