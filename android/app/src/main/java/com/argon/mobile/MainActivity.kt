package com.argon.mobile

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.argon.mobile.ui.components.ArgonTab
import com.argon.mobile.ui.components.FloatingNavBar
import com.argon.mobile.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ArgonTheme {
                    ArgonAppShell()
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
}

@Composable
fun ArgonAppShell() {
    val state by EngineHolder.uiState.collectAsState()
    var currentTab by remember { mutableStateOf(ArgonTab.DOWNLOADS) }
    var urlInput by remember { mutableStateOf("") }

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
                    tab = currentTab
                )

                state.error?.let { err ->
                    StatusBanner(
                        text = err,
                        isError = true,
                        onDismiss = { EngineHolder.clearMessages() }
                    )
                }
                state.infoMessage?.let { info ->
                    StatusBanner(
                        text = info,
                        isError = false,
                        onDismiss = { EngineHolder.clearMessages() }
                    )
                }

                when (currentTab) {
                    ArgonTab.DOWNLOADS -> DownloadsScreen(
                        items = state.downloads,
                        urlInput = urlInput,
                        onUrlChange = { urlInput = it },
                        onStartDownload = { url ->
                            EngineHolder.addDownload(url)
                            urlInput = ""
                        }
                    )
                    ArgonTab.FLOW -> FlowScreen(state = state)
                    ArgonTab.SETTINGS -> SettingsScreen(state = state)
                }
            }

            FloatingNavBar(
                currentTab = currentTab,
                flowBadgeCount = state.flowPairings.size + state.flowIncoming.size,
                onSelectTab = { currentTab = it }
            )
        }
    }
}

@Composable
private fun CompactHeader(initialized: Boolean, tab: ArgonTab) {
    val subtitle = when (tab) {
        ArgonTab.DOWNLOADS -> "مدير التنزيلات"
        ArgonTab.FLOW -> "المشاركة المحلية المشفرة"
        ArgonTab.SETTINGS -> "إعدادات النظام"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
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
            color = ArgonSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, ArgonBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (initialized) ArgonSuccess else ArgonTextSecondary)
                )
                Text(
                    text = if (initialized) "v3.1.5" else "جاري التشغيل",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextPrimary
                )
            }
        }
    }
}

@Composable
private fun StatusBanner(text: String, isError: Boolean, onDismiss: () -> Unit) {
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
                Text("إغلاق", color = ArgonPrimary)
            }
        }
    }
}

private enum class DownloadFilter(val label: String) {
    ALL("الكل"),
    ACTIVE("نشط"),
    COMPLETED("مكتمل")
}

@Composable
private fun DownloadsScreen(
    items: List<DownloadItem>,
    urlInput: String,
    onUrlChange: (String) -> Unit,
    onStartDownload: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }

    val filtered = remember(items, searchQuery, filter) {
        items.filter { item ->
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> !item.status.equals("Completed", ignoreCase = true)
                DownloadFilter.COMPLETED -> item.status.equals("Completed", ignoreCase = true)
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.filename.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = {
                            Text("ألصق رابط التنزيل المباشر هنا...", color = ArgonTextSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArgonPrimary,
                            unfocusedBorderColor = ArgonBorder,
                            focusedContainerColor = ArgonSurfaceVariant,
                            unfocusedContainerColor = ArgonSurfaceVariant,
                            focusedTextColor = ArgonTextPrimary,
                            unfocusedTextColor = ArgonTextPrimary
                        ),
                        trailingIcon = {
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                if (!clip.isNullOrBlank()) {
                                    onUrlChange(clip)
                                }
                            }) {
                                Icon(
                                    Icons.Default.ContentPaste,
                                    contentDescription = "لصق",
                                    tint = ArgonTextSecondary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        enabled = urlInput.isNotBlank(),
                        onClick = { onStartDownload(urlInput) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArgonPrimary,
                            contentColor = ArgonOnPrimary,
                            disabledContainerColor = ArgonSurfaceVariant,
                            disabledContentColor = ArgonTextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("بدء التنزيل", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DownloadFilter.entries.forEach { entry ->
                    val selected = filter == entry
                    Surface(
                        color = if (selected) ArgonPrimary else ArgonSurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { filter = entry }
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) ArgonOnPrimary else ArgonTextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("بحث في التنزيلات...", color = ArgonTextSecondary) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = ArgonTextSecondary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArgonBorder,
                        unfocusedBorderColor = ArgonBorder,
                        focusedContainerColor = ArgonSurface,
                        unfocusedContainerColor = ArgonSurface,
                        focusedTextColor = ArgonTextPrimary,
                        unfocusedTextColor = ArgonTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (items.isEmpty()) "لا توجد تنزيلات حالياً" else "لا توجد نتائج مطابقة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ArgonTextSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                DownloadItemCard(item)
            }
        }
    }
}

@Composable
private fun DownloadItemCard(item: DownloadItem) {
    val ext = item.filename.substringAfterLast('.', "FILE").uppercase().take(4)
    val isDownloading = item.status.equals("Downloading", ignoreCase = true)
    val isCompleted = item.status.equals("Completed", ignoreCase = true)

    Surface(
        color = ArgonSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArgonBorder)
                ) {
                    Text(
                        text = ext,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCompleted) ArgonSuccess else ArgonPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.filename,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    val speedStr = if (item.speedBytesPerSec > 0) {
                        " • ${formatBytes(item.speedBytesPerSec.toLong())}/s"
                    } else ""
                    Text(
                        text = "${statusLabel(item.status)} • ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}$speedStr",
                        style = TextStyle(
                            fontSize = MaterialTheme.typography.bodySmall.fontSize,
                            fontFeatureSettings = "tnum"
                        ),
                        color = ArgonTextSecondary
                    )
                    item.exportedPath?.let { path ->
                        Text(
                            text = path,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (item.totalBytes > 0 && !isCompleted) {
                Spacer(Modifier.height(10.dp))
                val progress = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = ArgonPrimary,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (isDownloading) {
                    IconButton(onClick = { EngineHolder.pauseDownload(item.id) }) {
                        Icon(Icons.Default.Pause, contentDescription = "إيقاف مؤقت", tint = ArgonPrimary)
                    }
                } else if (!isCompleted) {
                    IconButton(onClick = { EngineHolder.resumeDownload(item.id) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "استئناف", tint = ArgonPrimary)
                    }
                }
                IconButton(onClick = { EngineHolder.removeDownload(item.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = ArgonTextSecondary)
                }
            }
        }
    }
}

@Composable
private fun FlowScreen(state: EngineUiState) {
    var addressInput by remember { mutableStateOf("") }
    var targetPeerForText by remember { mutableStateOf<FlowPeerItem?>(null) }
    var pendingFilePeerId by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val peerId = pendingFilePeerId
        if (peerId != null && uris.isNotEmpty()) {
            EngineHolder.sendFilesFromUris(peerId, uris)
        }
        pendingFilePeerId = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "argon-flow/2",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ArgonTextPrimary
                        )
                        Text(
                            text = if (state.flowEnabled) "نشط على الشبكة (${state.deviceName})" else "معطل — فعّله للاكتشاف والاستقبال",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.flowEnabled) ArgonSuccess else ArgonTextSecondary
                        )
                    }
                    Switch(
                        checked = state.flowEnabled,
                        onCheckedChange = { EngineHolder.toggleFlow(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ArgonOnPrimary,
                            checkedTrackColor = ArgonPrimary,
                            uncheckedThumbColor = ArgonTextSecondary,
                            uncheckedTrackColor = ArgonSurfaceVariant,
                            uncheckedBorderColor = ArgonBorder
                        )
                    )
                }
            }
        }

        if (state.pendingSharedFiles.isNotEmpty()) {
            item {
                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ArgonPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${state.pendingSharedFiles.size} ملف جاهز للإرسال",
                            style = MaterialTheme.typography.titleSmall,
                            color = ArgonPrimary
                        )
                        Text(
                            text = "فعّل المشاركة واختر \"إرسال المنتظر\" على جهاز موثوق.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonTextSecondary
                        )
                    }
                }
            }
        }

        items(state.flowPairings, key = { "pair_${it.id}" }) { pairing ->
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("طلب اقتران: ${pairing.peerName}", fontWeight = FontWeight.SemiBold, color = ArgonTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = pairing.code,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ArgonPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { EngineHolder.confirmPairing(pairing.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("تأكيد")
                        }
                        OutlinedButton(
                            onClick = { EngineHolder.confirmPairing(pairing.id, false) },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("رفض", color = ArgonTextSecondary)
                        }
                    }
                }
            }
        }

        items(state.flowIncoming, key = { "inc_${it.id}" }) { inc ->
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("وارد من ${inc.peerName}", fontWeight = FontWeight.SemiBold, color = ArgonTextPrimary)
                    Text("${inc.name} (${formatBytes(inc.size)})", color = ArgonTextSecondary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { EngineHolder.respondIncoming(inc.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("قبول")
                        }
                        OutlinedButton(
                            onClick = { EngineHolder.respondIncoming(inc.id, false) },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("رفض", color = ArgonTextSecondary)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    placeholder = { Text("اتصال مباشر IP:Port", color = ArgonTextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArgonPrimary,
                        unfocusedBorderColor = ArgonBorder,
                        focusedContainerColor = ArgonSurface,
                        unfocusedContainerColor = ArgonSurface,
                        focusedTextColor = ArgonTextPrimary,
                        unfocusedTextColor = ArgonTextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = state.flowEnabled && addressInput.isNotBlank(),
                    onClick = {
                        EngineHolder.connectFlowPeer(addressInput)
                        addressInput = ""
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArgonPrimary,
                        contentColor = ArgonOnPrimary,
                        disabledContainerColor = ArgonSurfaceVariant,
                        disabledContentColor = ArgonTextSecondary
                    ),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("اتصال")
                }
            }
        }

        if (state.flowPeers.isNotEmpty()) {
            item {
                Text(
                    "الأجهزة",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArgonTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        items(state.flowPeers, key = { it.id }) { peer ->
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleMedium, color = ArgonTextPrimary)
                            Text(
                                "${peer.address} • ${if (peer.trusted) "موثوق" else "غير مقترن"} • ${if (peer.online) "متصل" else "غير متصل"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (peer.online) ArgonSuccess else ArgonTextSecondary
                            )
                        }
                        if (peer.trusted) {
                            TextButton(onClick = { EngineHolder.revokePeer(peer.id) }) {
                                Text("إلغاء الثقة", color = ArgonError, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!peer.trusted) {
                            Button(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { EngineHolder.pairPeer(peer.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("اقتران")
                            }
                        } else {
                            if (state.pendingSharedFiles.isNotEmpty()) {
                                Button(
                                    enabled = state.flowEnabled && peer.online,
                                    onClick = { EngineHolder.sendFilesFromUris(peer.id, state.pendingSharedFiles) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("إرسال المنتظر")
                                }
                            }
                            Button(
                                enabled = state.flowEnabled && peer.online,
                                onClick = {
                                    pendingFilePeerId = peer.id
                                    filePicker.launch(arrayOf("*/*"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ملفات")
                            }
                            OutlinedButton(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { targetPeerForText = peer },
                                border = BorderStroke(1.dp, ArgonBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = ArgonPrimary
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("نص", color = ArgonPrimary)
                            }
                        }
                    }
                }
            }
        }

        if (state.flowTransfers.isNotEmpty()) {
            item {
                Text(
                    "عمليات النقل",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArgonTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        items(state.flowTransfers, key = { "tr_${it.id}" }) { tr ->
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ArgonTextPrimary)
                            Text(
                                "${tr.direction} • ${tr.peerName} • ${tr.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary
                            )
                        }
                        if (tr.status == "active" || tr.status == "pending") {
                            IconButton(onClick = { EngineHolder.cancelFlowTransfer(tr.id) }) {
                                Icon(Icons.Default.Close, contentDescription = "إلغاء", tint = ArgonTextSecondary)
                            }
                        }
                    }
                    if (tr.total > 0 && tr.status == "active") {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (tr.bytes.toFloat() / tr.total.toFloat()).coerceIn(0f, 1f) },
                            color = ArgonPrimary,
                            trackColor = ArgonSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }
                }
            }
        }
    }

    targetPeerForText?.let { peer ->
        SendTextDialog(
            peerName = peer.name,
            onDismiss = { targetPeerForText = null },
            onSend = { msg ->
                EngineHolder.sendText(peer.id, msg)
                targetPeerForText = null
            }
        )
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun SettingsScreen(state: EngineUiState) {
    val context = LocalContext.current
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    var ignoringBattery by remember {
        mutableStateOf(pm.isIgnoringBatteryOptimizations(context.packageName))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("وضع Wi-Fi فقط", style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        Text(
                            "منع التنزيلات والمشاركة عبر بيانات الهاتف",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonTextSecondary
                        )
                    }
                    Switch(
                        checked = state.wifiOnly,
                        onCheckedChange = { EngineHolder.setWifiOnly(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ArgonOnPrimary,
                            checkedTrackColor = ArgonPrimary,
                            uncheckedThumbColor = ArgonTextSecondary,
                            uncheckedTrackColor = ArgonSurfaceVariant,
                            uncheckedBorderColor = ArgonBorder
                        )
                    )
                }
            }
        }

        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("استثناء توفير طاقة البطارية", style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (ignoringBattery) "مفعّل — التطبيق محمي من الإيقاف في الخلفية"
                        else "موصى به لحماية التنزيلات الطويلة عند إطفاء الشاشة",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ignoringBattery) ArgonSuccess else ArgonTextSecondary
                    )
                    if (!ignoringBattery) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                                ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("تفعيل الاستثناء")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = ArgonSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoRow("اسم الجهاز", state.deviceName)
                    InfoRow("مجلد الحفظ", "Downloads/ARGON")
                    InfoRow("البروتوكول", "argon-flow/2")
                    InfoRow("الإصدار", "3.1.5 (Kotlin + Rust)")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { EngineHolder.clearCompletedDownloads() },
                border = BorderStroke(1.dp, ArgonBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("مسح التنزيلات المكتملة", color = ArgonTextPrimary)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary)
    }
}

@Composable
private fun SendTextDialog(
    peerName: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        containerColor = ArgonSurface,
        onDismissRequest = onDismiss,
        title = { Text("إرسال نص إلى $peerName", color = ArgonTextPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("الرسالة", color = ArgonTextSecondary) },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArgonPrimary,
                    unfocusedBorderColor = ArgonBorder,
                    focusedTextColor = ArgonTextPrimary,
                    unfocusedTextColor = ArgonTextPrimary
                )
            )
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = { onSend(text) },
                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary)
            ) {
                Text("إرسال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = ArgonTextSecondary) }
        }
    )
}

private fun statusLabel(status: String): String = when {
    status.equals("Downloading", ignoreCase = true) -> "جاري التنزيل"
    status.equals("Completed", ignoreCase = true) -> "مكتمل"
    status.equals("Paused", ignoreCase = true) -> "متوقف مؤقتاً"
    status.equals("Queued", ignoreCase = true) -> "في الطابور"
    status.equals("Error", ignoreCase = true) -> "خطأ"
    else -> status
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return String.format("%.1f %s", value, units[idx])
}
