package com.argon.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.argon.mobile.ui.AppLang
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonTab
import com.argon.mobile.ui.components.FloatingNavBar
import com.argon.mobile.ui.screens.DownloadsScreen
import com.argon.mobile.ui.screens.FlowScreen
import com.argon.mobile.ui.screens.SettingsScreen
import com.argon.mobile.ui.stringsFor
import com.argon.mobile.ui.theme.*

class MainActivity : ComponentActivity() {
    private var shortcutEvent by mutableStateOf<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val state by EngineHolder.uiState.collectAsState()
            val direction = if (state.lang == AppLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ArgonTheme {
                    ArgonAppShell(state = state, shortcutEvent = shortcutEvent)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            ACTION_PASTE_DOWNLOAD -> {
                val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                if (!clip.isNullOrBlank()) {
                    EngineHolder.setPendingSharedUrl(clip)
                }
                shortcutEvent = System.currentTimeMillis() to ACTION_PASTE_DOWNLOAD
            }
            ACTION_OPEN_FLOW -> {
                shortcutEvent = System.currentTimeMillis() to ACTION_OPEN_FLOW
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank() && (text.contains("http://") || text.contains("https://"))) {
                    val url = Regex("""https?://\S+""").find(text)?.value ?: text.trim()
                    EngineHolder.setPendingSharedUrl(url)
                    return
                }
                @Suppress("DEPRECATION")
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    EngineHolder.setPendingSharedFiles(listOf(streamUri))
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty()) {
                    EngineHolder.setPendingSharedFiles(uris)
                }
            }
        }
    }

    companion object {
        const val ACTION_PASTE_DOWNLOAD = "com.argon.mobile.ACTION_PASTE_DOWNLOAD"
        const val ACTION_OPEN_FLOW = "com.argon.mobile.ACTION_OPEN_FLOW"
    }
}

@Composable
fun ArgonAppShell(state: EngineUiState, shortcutEvent: Pair<Long, String>? = null) {
    val strings = remember(state.lang) { stringsFor(state.lang) }
    var currentTab by remember { mutableStateOf(ArgonTab.DOWNLOADS) }
    var urlInput by remember { mutableStateOf("") }

    LaunchedEffect(shortcutEvent) {
        when (shortcutEvent?.second) {
            MainActivity.ACTION_PASTE_DOWNLOAD -> currentTab = ArgonTab.DOWNLOADS
            MainActivity.ACTION_OPEN_FLOW -> currentTab = ArgonTab.FLOW
        }
    }

    LaunchedEffect(state.pendingSharedUrl) {
        state.pendingSharedUrl?.let { url ->
            urlInput = url
            currentTab = ArgonTab.DOWNLOADS
            EngineHolder.setPendingSharedUrl(null)
        }
    }

    LaunchedEffect(state.pendingSharedFiles) {
        if (state.pendingSharedFiles.isNotEmpty()) {
            currentTab = ArgonTab.FLOW
        }
    }

    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    Surface(
        color = ArgonBackground,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                CompactHeader(
                    initialized = state.initialized,
                    activeDownloads = state.downloads.count { it.status.equals("Downloading", ignoreCase = true) },
                    flowEnabled = state.flowEnabled,
                    version = state.appVersion,
                    tab = currentTab,
                    strings = strings
                )

                state.error?.let { err ->
                    StatusBanner(
                        text = err,
                        isError = true,
                        dismissLabel = strings.dismiss,
                        onDismiss = { EngineHolder.clearMessages() }
                    )
                }
                state.infoMessage?.let { info ->
                    StatusBanner(
                        text = info,
                        isError = false,
                        dismissLabel = strings.dismiss,
                        onDismiss = { EngineHolder.clearMessages() }
                    )
                }

                when (currentTab) {
                    ArgonTab.DOWNLOADS -> DownloadsScreen(
                        items = state.downloads,
                        strings = strings,
                        urlInput = urlInput,
                        probingMedia = state.probingMedia,
                        mediaProbe = state.mediaProbe,
                        mediaProbeError = state.mediaProbeError,
                        onUrlChange = { next ->
                            urlInput = next
                            if (next.isBlank()) {
                                EngineHolder.clearMediaProbe()
                            }
                        },
                        onStartDownload = { url, mediaInfoJson ->
                            EngineHolder.addDownload(url = url, mediaInfoJson = mediaInfoJson)
                            urlInput = ""
                        },
                        onOpenFlow = { currentTab = ArgonTab.FLOW }
                    )
                    ArgonTab.FLOW -> FlowScreen(state = state, strings = strings)
                    ArgonTab.SETTINGS -> SettingsScreen(state = state, strings = strings)
                }
            }

            FloatingNavBar(
                currentTab = currentTab,
                strings = strings,
                flowBadgeCount = state.flowPairings.size + state.flowIncoming.size,
                settingsUpdateBadge = state.availableUpdate != null,
                onSelectTab = { currentTab = it }
            )
        }
    }
}

@Composable
private fun CompactHeader(
    initialized: Boolean,
    activeDownloads: Int,
    flowEnabled: Boolean,
    version: String,
    tab: ArgonTab,
    strings: UiStrings,
) {
    val subtitle = when (tab) {
        ArgonTab.DOWNLOADS -> strings.subtitleDownloads
        ArgonTab.FLOW -> strings.subtitleFlow
        ArgonTab.SETTINGS -> strings.subtitleSettings
    }
    val dotColor = when {
        !initialized -> ArgonWarning
        activeDownloads > 0 -> ArgonAccent
        flowEnabled -> ArgonSuccess
        else -> ArgonSuccess.copy(alpha = 0.75f)
    }
    val statusText = when {
        !initialized -> strings.startingEngine
        activeDownloads > 0 -> "$activeDownloads ${strings.filterActive}"
        flowEnabled -> "Flow"
        else -> strings.statusReady
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "ARGON",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ArgonTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ArgonTextSecondary
            )
        }

        Surface(
            color = ArgonSurfaceVariant,
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextPrimary
                )
            }
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    isError: Boolean,
    dismissLabel: String,
    onDismiss: () -> Unit,
) {
    Surface(
        color = ArgonSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isError) ArgonError.copy(alpha = 0.6f) else ArgonBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) ArgonError else ArgonTextPrimary
            )
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = ArgonPrimary)
            }
        }
    }
}
