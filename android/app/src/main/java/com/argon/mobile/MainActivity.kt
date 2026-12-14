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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                ArgonHomeScreen()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArgonHomeScreen() {
    val state by EngineHolder.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var prefillUrl by remember { mutableStateOf("") }

    LaunchedEffect(state.pendingSharedUrl) {
        state.pendingSharedUrl?.let { url ->
            prefillUrl = url
            selectedTab = 0
            showAddDialog = true
            EngineHolder.setPendingSharedUrl(null)
        }
    }

    LaunchedEffect(state.pendingSharedFiles) {
        if (state.pendingSharedFiles.isNotEmpty()) {
            selectedTab = 1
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ARGON", fontWeight = FontWeight.Bold)
                        Text(
                            if (state.initialized) "v3.1.4 • Rust Core Active" else "Starting engine...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0 && state.initialized) {
                FloatingActionButton(onClick = {
                    prefillUrl = ""
                    showAddDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Download")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Download, contentDescription = null) },
                    label = { Text("Downloads") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Share, contentDescription = null) },
                    label = { Text("Flow v2") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            state.error?.let { err ->
                BannerCard(
                    text = err,
                    isError = true,
                    onDismiss = { EngineHolder.clearMessages() }
                )
            }
            state.infoMessage?.let { info ->
                BannerCard(
                    text = info,
                    isError = false,
                    onDismiss = { EngineHolder.clearMessages() }
                )
            }

            when (selectedTab) {
                0 -> DownloadsTab(state.downloads)
                1 -> FlowTab(state)
                2 -> SettingsTab(state)
            }
        }
    }

    if (showAddDialog) {
        AddDownloadDialog(
            initialUrl = prefillUrl,
            onDismiss = { showAddDialog = false },
            onConfirm = { url, name ->
                EngineHolder.addDownload(url, name)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun BannerCard(text: String, isError: Boolean, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text,
                modifier = Modifier.weight(1f),
                color = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    }
}

@Composable
private fun DownloadsTab(items: List<DownloadItem>) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No downloads yet. Tap + or share a URL from your browser.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        items(items, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        item.filename,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    val speedText = if (item.speedBytesPerSec > 0) {
                        " • ${formatBytes(item.speedBytesPerSec.toLong())}/s"
                    } else ""
                    Text(
                        "${item.status} • ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}$speedText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    item.exportedPath?.let { exported ->
                        Text(
                            "Saved: $exported",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (item.totalBytes > 0 && !item.status.equals("Completed", ignoreCase = true)) {
                        Spacer(Modifier.height(8.dp))
                        val progress = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (item.status.equals("Downloading", ignoreCase = true)) {
                            IconButton(onClick = { EngineHolder.pauseDownload(item.id) }) {
                                Icon(Icons.Default.Pause, contentDescription = "Pause")
                            }
                        } else if (!item.status.equals("Completed", ignoreCase = true)) {
                            IconButton(onClick = { EngineHolder.resumeDownload(item.id) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                            }
                        }
                        IconButton(onClick = { EngineHolder.removeDownload(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowTab(state: EngineUiState) {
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
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("argon-flow/2", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.flowEnabled) "Active on LAN (${state.deviceName})" else "Disabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.flowEnabled,
                        onCheckedChange = { EngineHolder.toggleFlow(it) }
                    )
                }
            }
        }

        if (state.pendingSharedFiles.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "${state.pendingSharedFiles.size} file(s) ready to share",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Enable Flow v2 and tap 'Send Queued' on a trusted device below.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        items(state.flowPairings, key = { "pair_${it.id}" }) { pairing ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Pairing Request: ${pairing.peerName}", fontWeight = FontWeight.Bold)
                    Text("Compare 6-digit code: ${pairing.code}", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { EngineHolder.confirmPairing(pairing.id, true) }) {
                            Text("Confirm")
                        }
                        OutlinedButton(onClick = { EngineHolder.confirmPairing(pairing.id, false) }) {
                            Text("Reject")
                        }
                    }
                }
            }
        }

        items(state.flowIncoming, key = { "inc_${it.id}" }) { inc ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Incoming ${inc.kind} from ${inc.peerName}", fontWeight = FontWeight.Bold)
                    Text("${inc.name} (${formatBytes(inc.size)})")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { EngineHolder.respondIncoming(inc.id, true) }) {
                            Text("Accept")
                        }
                        OutlinedButton(onClick = { EngineHolder.respondIncoming(inc.id, false) }) {
                            Text("Decline")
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
                    label = { Text("Connect IP:Port") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = state.flowEnabled && addressInput.isNotBlank(),
                    onClick = {
                        EngineHolder.connectFlowPeer(addressInput)
                        addressInput = ""
                    }
                ) {
                    Text("Connect")
                }
            }
        }

        if (state.flowPeers.isNotEmpty()) {
            item {
                Text("Devices", style = MaterialTheme.typography.titleSmall)
            }
        }

        items(state.flowPeers, key = { it.id }) { peer ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(peer.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${peer.address} • ${if (peer.trusted) "Trusted" else "Untrusted"} • ${if (peer.online) "Online" else "Offline"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!peer.trusted) {
                            Button(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { EngineHolder.pairPeer(peer.id) }
                            ) {
                                Text("Pair")
                            }
                        } else {
                            if (state.pendingSharedFiles.isNotEmpty()) {
                                Button(
                                    enabled = state.flowEnabled && peer.online,
                                    onClick = {
                                        EngineHolder.sendFilesFromUris(peer.id, state.pendingSharedFiles)
                                    }
                                ) {
                                    Text("Send Queued")
                                }
                            }
                            OutlinedButton(
                                enabled = state.flowEnabled && peer.online,
                                onClick = {
                                    pendingFilePeerId = peer.id
                                    filePicker.launch(arrayOf("*/*"))
                                }
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Files")
                            }
                            OutlinedButton(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { targetPeerForText = peer }
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Text")
                            }
                        }
                    }
                }
            }
        }

        if (state.flowTransfers.isNotEmpty()) {
            item {
                Text("Transfers", style = MaterialTheme.typography.titleSmall)
            }
        }

        items(state.flowTransfers, key = { "tr_${it.id}" }) { tr ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${tr.direction} • ${tr.peerName} • ${tr.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (tr.status == "active" || tr.status == "pending") {
                            IconButton(onClick = { EngineHolder.cancelFlowTransfer(tr.id) }) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel")
                            }
                        }
                    }
                    if (tr.total > 0 && tr.status == "active") {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (tr.bytes.toFloat() / tr.total.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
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

@Composable
private fun SettingsTab(state: EngineUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wi-Fi Only Mode", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Block downloads and LAN sharing on cellular data",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.wifiOnly,
                    onCheckedChange = { EngineHolder.setWifiOnly(it) }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Device Name: ${state.deviceName}", style = MaterialTheme.typography.bodyMedium)
                Text("Export Folder: Downloads/ARGON", style = MaterialTheme.typography.bodyMedium)
                Text("Protocol: argon-flow/2", style = MaterialTheme.typography.bodyMedium)
                Text("Version: 3.1.4 (Native Kotlin + Rust)", style = MaterialTheme.typography.bodySmall)
            }
        }

        OutlinedButton(
            onClick = { EngineHolder.clearCompletedDownloads() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Clear Completed Downloads")
        }
    }
}

@Composable
private fun AddDownloadDialog(
    initialUrl: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String, String?) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var filename by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Download") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Direct URL (HTTP/HTTPS)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text("Filename (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = url.isNotBlank(),
                onClick = { onConfirm(url, filename.takeIf { it.isNotBlank() }) }
            ) {
                Text("Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SendTextDialog(
    peerName: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send Text to $peerName") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Message") },
                minLines = 3
            )
        },
        confirmButton = {
            Button(enabled = text.isNotBlank(), onClick = { onSend(text) }) {
                Text("Send")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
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
