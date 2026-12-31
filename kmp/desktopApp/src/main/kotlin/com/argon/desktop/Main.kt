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
import com.argon.core.model.MainTab
import com.argon.core.state.ArgonAppStore
import com.argon.ui.components.ArgonAppShell
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.components.CommandPalette
import com.argon.ui.components.CommandPaletteItem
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
import java.awt.Color as AwtColor
import java.util.concurrent.atomic.AtomicReference
import kotlin.system.exitProcess

fun main(args: Array<String>) {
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

    val bridgeToken = DesktopPlatformAdapter.loadOrCreateBridgeToken()
    val engineBridge: ArgonEngineBridge = runCatching {
        UniffiEngineAdapter.configureNativeLibraryPath()
        val appData = File(
            System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: System.getProperty("user.home"),
            "ARGON"
        )
        val downloads = File(System.getProperty("user.home"), "Downloads/ARGON")
        val deviceName = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("ARGON Desktop")
        var bridgeRef: RealArgonEngineBridge? = null
        val adapter = UniffiEngineAdapter(
            stateDir = File(appData, "state"),
            downloadDir = downloads,
            flowStorageDir = File(appData, "flow"),
            flowReceiveDir = File(downloads, "Flow"),
            deviceName = deviceName,
            onDownloadsChanged = { bridgeRef?.refreshAllSync() },
            onFlowChanged = { bridgeRef?.refreshAllSync() },
        )
        RealArgonEngineBridge(adapter).also { bridgeRef = it }
    }.getOrElse { err ->
        System.err.println("[ARGON] Falling back to FakeArgonEngineBridge: ${err.message}")
        FakeArgonEngineBridge(preset = FakeBridgePreset.ACTIVE_SHOWCASE)
    }
    val appStore = ArgonAppStore(bridge = engineBridge)

    val bridgeServer = BrowserBridgeServer(
        expectedToken = { bridgeToken },
        handler = object : BrowserBridgeHandler {
            override fun onAddDownload(payload: BrowserDownloadPayload): Result<BridgeAddResult> {
                val segments = appStore.settings.settings.value.defaultSegments
                val result = runBlocking {
                    appStore.downloads.addDownload(
                        url = payload.url,
                        filename = payload.filename,
                        segments = segments,
                    )
                }
                return result.map { taskId ->
                    appStore.postNotice("Captured from browser: ${payload.filename ?: payload.url}")
                    BridgeAddResult(
                        taskId = taskId,
                        awaitingBrowserCommit = payload.requestId != null
                    )
                }
            }

            override fun onHandoff(requestId: String, action: String): Result<BridgeAddResult?> {
                return Result.success(BridgeAddResult(taskId = requestId, awaitingBrowserCommit = action == "status"))
            }
        }
    )

    runCatching { bridgeServer.start() }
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

        DisposableEffect(Unit) {
            trayController.install()
            clipboardWatcher.start(scope)
            onDispose {
                clipboardWatcher.close()
                trayController.close()
                bridgeServer.close()
                singleInstance.close()
            }
        }

        Window(
            visible = windowVisible,
            onCloseRequest = {
                windowVisible = false
            },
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
                bridgePort = bridgeServer.boundPort,
                bridgeListening = bridgeServer.isRunning,
                isMaximized = windowState.placement == WindowPlacement.Maximized,
                onMinimize = { windowState.isMinimized = true },
                onToggleMaximize = {
                    windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                        WindowPlacement.Floating
                    } else {
                        WindowPlacement.Maximized
                    }
                },
                onClose = {
                    windowVisible = false
                }
            )
        }
    }
}

@Composable
private fun WindowScope.DesktopRootContent(
    appStore: ArgonAppStore,
    bridgePort: Int,
    bridgeListening: Boolean,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settings by appStore.settings.settings.collectAsState()
    val dlSnap by appStore.downloads.snapshot.collectAsState()
    val flowSnap by appStore.flow.snapshot.collectAsState()
    val activeTab by appStore.activeTab.collectAsState()
    val paletteOpen by appStore.commandPaletteOpen.collectAsState()
    val statusNotice by appStore.statusNotice.collectAsState()

    val isArabic = settings.language == AppLanguage.AR
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val strings = remember(settings.language) { argonStrings(settings.language) }

    val speedHistory = remember { mutableStateListOf<Double>() }
    LaunchedEffect(dlSnap.stats.totalSpeedBytesPerSec) {
        speedHistory.add(dlSnap.stats.totalSpeedBytesPerSec)
        if (speedHistory.size > 24) {
            speedHistory.removeAt(0)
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
                    engineReady = true,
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
                    DesktopTabContent(
                        activeTab = activeTab,
                        bridgePort = bridgePort,
                        bridgeListening = bridgeListening,
                        isArabic = isArabic,
                        taskCount = dlSnap.tasks.size,
                        peerCount = flowSnap.peers.size,
                        strings = strings,
                    )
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

@Composable
private fun DesktopTabContent(
    activeTab: MainTab,
    bridgePort: Int,
    bridgeListening: Boolean,
    isArabic: Boolean,
    taskCount: Int,
    peerCount: Int,
    strings: com.argon.core.i18n.ArgonStrings,
) {
    Surface(
        color = ArgonPanel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val heading = when (activeTab) {
                MainTab.DOWNLOADS -> strings.tabDownloads
                MainTab.FLOW -> strings.tabFlow
                MainTab.HISTORY -> strings.tabHistory
                MainTab.BROWSER -> strings.tabBrowser
                MainTab.SETTINGS -> strings.tabSettings
            }
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                color = ArgonPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when (activeTab) {
                    MainTab.DOWNLOADS -> if (isArabic) "عدد المهام الجاهزة: $taskCount" else "Loaded tasks: $taskCount"
                    MainTab.FLOW -> if (isArabic) "الأجهزة المكتشفة: $peerCount" else "Discovered peers: $peerCount"
                    MainTab.BROWSER -> if (isArabic) {
                        if (bridgeListening) "جسر المتصفح يعمل على" else "جسر المتصفح متوقف"
                    } else {
                        if (bridgeListening) "Browser bridge listening on" else "Browser bridge stopped"
                    }
                    else -> if (isArabic) "مضيف سطح المكتب جاهز" else "Desktop host ready"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ArgonMuted,
            )
            if (activeTab == MainTab.BROWSER && bridgeListening) {
                Spacer(modifier = Modifier.height(4.dp))
                ArgonLtrText(
                    text = "http://127.0.0.1:$bridgePort",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArgonPrimary,
                )
            }
        }
    }
}
