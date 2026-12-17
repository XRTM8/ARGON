package com.argon.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.EngineHolder
import com.argon.mobile.EngineUiState
import com.argon.mobile.FlowPeerItem
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.QrHelpers
import com.argon.mobile.ui.theme.*
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

private enum class FlowSubTab { DEVICES, CLIPBOARD }

@Composable
fun FlowScreen(state: EngineUiState, strings: UiStrings) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(FlowSubTab.DEVICES) }
    var addressInput by remember { mutableStateOf("") }
    var targetPeerForText by remember { mutableStateOf<FlowPeerItem?>(null) }
    var pendingFilePeerId by remember { mutableStateOf<String?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val peerId = pendingFilePeerId
        if (peerId != null && uris.isNotEmpty()) {
            EngineHolder.sendFilesFromUris(peerId, uris)
        }
        pendingFilePeerId = null
    }

    val qrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@rememberLauncherForActivityResult
        val endpoint = QrHelpers.parseQrEndpoint(contents)
        if (endpoint != null) {
            if (!state.flowEnabled) EngineHolder.toggleFlow(true)
            EngineHolder.connectFlowPeer(endpoint)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp),
                border = if (state.flowEnabled) {
                    BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.35f))
                } else {
                    ArgonObsidianBorder
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (state.flowEnabled) {
                                argonTintedCardBrush(ArgonTelemetry, 0.07f)
                            } else {
                                ArgonObsidianCardBrush
                            }
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.flowTitleFriendly,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ArgonTextPrimary
                        )
                        Text(
                            text = if (state.flowEnabled) "${strings.flowActiveOnLan} (${state.deviceName})" else strings.flowDisabled,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.flowEnabled) ArgonSuccess else ArgonTextSecondary
                        )
                    }
                    Switch(
                        checked = state.flowEnabled,
                        onCheckedChange = { EngineHolder.toggleFlow(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ArgonOnAccent,
                            checkedTrackColor = ArgonAccent,
                            uncheckedThumbColor = ArgonTextSecondary,
                            uncheckedTrackColor = ArgonSurfaceVariant,
                            uncheckedBorderColor = ArgonBorder
                        )
                    )
                }
            }
        }

        if (state.flowEnabled || state.flowPairings.isNotEmpty() || state.flowIncoming.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FlowSubTab.DEVICES to strings.flowDevicesSubtab,
                        FlowSubTab.CLIPBOARD to "${strings.flowClipboardSubtab} (${state.flowClipboard.size})"
                    ).forEach { (tab, label) ->
                        val selected = subTab == tab
                        Surface(
                            color = if (selected) ArgonSurfaceElevated else ArgonSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { subTab = tab }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        if (subTab == FlowSubTab.CLIPBOARD) {
            if (state.flowClipboard.isEmpty()) {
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
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(strings.clipboardEmpty, color = ArgonTextSecondary)
                        }
                    }
                }
            } else {
                items(state.flowClipboard, key = { "clip_${it.id}" }) { clip ->
                    Surface(
                        color = ArgonSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(clip.peerName, style = MaterialTheme.typography.labelMedium, color = ArgonTextSecondary)
                                TextButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ARGON Flow", clip.text))
                                    EngineHolder.showInfo(strings.copied)
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.copy, color = ArgonPrimary)
                                }
                            }
                            Text(clip.text, color = ArgonTextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            return@LazyColumn
        }

        if (state.pendingSharedFiles.isNotEmpty()) {
            item {
                Surface(
                    color = ArgonSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.pendingSharedFiles.size} ${strings.queuedFilesReady}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ArgonAccent
                            )
                            Text(
                                text = strings.queuedFilesHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary
                            )
                        }
                        if (!state.flowEnabled) {
                            TextButton(onClick = { EngineHolder.toggleFlow(true) }) {
                                Text(strings.enableFlowNow, color = ArgonAccent, fontWeight = FontWeight.SemiBold)
                            }
                        }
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
                    Text("${strings.pairingRequest}: ${pairing.peerName}", fontWeight = FontWeight.SemiBold, color = ArgonTextPrimary)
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
                        ) { Text(strings.confirm) }

                        OutlinedButton(
                            onClick = { EngineHolder.confirmPairing(pairing.id, false) },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.reject, color = ArgonTextSecondary) }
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
                    Text("${strings.incomingFrom} ${inc.peerName}", fontWeight = FontWeight.SemiBold, color = ArgonTextPrimary)
                    Text("${inc.name} (${formatBytes(inc.size)})", color = ArgonTextSecondary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { EngineHolder.respondIncoming(inc.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.accept) }

                        OutlinedButton(
                            onClick = { EngineHolder.respondIncoming(inc.id, false) },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.decline, color = ArgonTextSecondary) }
                    }
                }
            }
        }

        if (!state.flowEnabled && state.flowPairings.isEmpty() && state.flowIncoming.isEmpty()) {
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(18.dp),
                    border = ArgonObsidianBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(argonTintedCardBrush(ArgonAccent, 0.06f))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = ArgonAccentSoft,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.3f)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        tint = ArgonAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = strings.flowGuideTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ArgonTextPrimary
                                )
                                Text(
                                    text = state.deviceName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArgonTextSecondary
                                )
                            }
                        }
                        Text(
                            text = strings.flowGuideSteps,
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonTextSecondary
                        )
                        Button(
                            onClick = { EngineHolder.toggleFlow(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArgonAccent,
                                contentColor = ArgonOnAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.enableFlowNow, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (state.flowEnabled) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            TextField(
                                value = addressInput,
                                onValueChange = { addressInput = it },
                                placeholder = { Text("192.168.1.5:54127", color = ArgonTextSecondary) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent,
                                    focusedContainerColor = ArgonSurfaceVariant,
                                    unfocusedContainerColor = ArgonSurfaceVariant,
                                    focusedTextColor = ArgonTextPrimary,
                                    unfocusedTextColor = ArgonTextPrimary,
                                    cursorColor = ArgonAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            enabled = addressInput.isNotBlank(),
                        onClick = {
                            EngineHolder.connectFlowPeer(addressInput)
                            addressInput = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArgonAccent,
                            contentColor = ArgonOnAccent,
                            disabledContainerColor = ArgonSurfaceVariant,
                            disabledContentColor = ArgonTextMuted
                        ),
                        modifier = Modifier.height(52.dp)
                    ) { Text(strings.connect) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = state.flowEnabled && state.flowAddresses.isNotEmpty(),
                        onClick = { showQrDialog = true },
                        border = BorderStroke(1.dp, ArgonBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.showQr, color = ArgonPrimary)
                    }

                    OutlinedButton(
                        onClick = {
                            val opts = ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setBeepEnabled(false)
                                setOrientationLocked(true)
                            }
                            qrScanner.launch(opts)
                        },
                        border = BorderStroke(1.dp, ArgonBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.scanQr, color = ArgonPrimary)
                    }
                }
            }
        }
        }

        if (state.flowPeers.isNotEmpty()) {
            item {
                Text(
                    strings.devicesTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = ArgonTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        items(state.flowPeers, key = { it.id }) { peer ->
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(18.dp),
                border = if (peer.online) {
                    BorderStroke(1.dp, ArgonTelemetry.copy(alpha = 0.28f))
                } else {
                    ArgonObsidianBorder
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArgonObsidianCardBrush)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.name, style = MaterialTheme.typography.titleMedium, color = ArgonTextPrimary)
                            Text(
                                "${peer.address} • ${if (peer.trusted) strings.trusted else strings.untrusted} • ${if (peer.online) strings.online else strings.offline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (peer.online) ArgonSuccess else ArgonTextSecondary
                            )
                        }
                        if (peer.trusted) {
                            TextButton(onClick = { EngineHolder.revokePeer(peer.id) }) {
                                Text(strings.revokeTrust, color = ArgonError, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!peer.trusted) {
                            Button(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { EngineHolder.pairPeer(peer.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(strings.pair) }
                        } else {
                            if (state.pendingSharedFiles.isNotEmpty()) {
                                Button(
                                    enabled = state.flowEnabled && peer.online,
                                    onClick = { EngineHolder.sendFilesFromUris(peer.id, state.pendingSharedFiles) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent),
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text(strings.sendQueued) }
                            }
                            Button(
                                enabled = state.flowEnabled && peer.online,
                                onClick = {
                                    pendingFilePeerId = peer.id
                                    filePicker.launch(arrayOf("*/*"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.files)
                            }
                            OutlinedButton(
                                enabled = state.flowEnabled && peer.online,
                                onClick = { targetPeerForText = peer },
                                border = BorderStroke(1.dp, ArgonBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = ArgonPrimary)
                                Spacer(Modifier.width(4.dp))
                                Text(strings.text, color = ArgonPrimary)
                            }
                        }
                    }
                }
            }
        }

        if (state.flowTransfers.isNotEmpty()) {
            item {
                Text(
                    strings.transfersTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = ArgonTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        items(state.flowTransfers, key = { "tr_${it.id}" }) { tr ->
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp),
                border = ArgonObsidianBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArgonObsidianCardBrush)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ArgonTextPrimary)
                            Text(
                                "${tr.direction} • ${tr.peerName} • ${tr.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextSecondary
                            )
                            tr.exported?.let { exp ->
                                Text(exp.displayPath, style = MaterialTheme.typography.labelSmall, color = ArgonSuccess)
                            }
                        }
                        if (tr.status == "active" || tr.status == "pending") {
                            IconButton(onClick = { EngineHolder.cancelFlowTransfer(tr.id) }) {
                                Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = ArgonTextSecondary)
                            }
                        } else if (tr.exported?.uri != null) {
                            IconButton(onClick = { EngineHolder.openExported(tr.exported) }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = strings.openFile, tint = ArgonPrimary)
                            }
                            IconButton(onClick = { EngineHolder.shareExported(tr.exported) }) {
                                Icon(Icons.Default.Share, contentDescription = strings.shareFile, tint = ArgonPrimary)
                            }
                        }
                    }
                    if (tr.total > 0 && tr.status == "active") {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (tr.bytes.toFloat() / tr.total.toFloat()).coerceIn(0f, 1f) },
                            color = ArgonTelemetry,
                            trackColor = ArgonSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }

    targetPeerForText?.let { peer ->
        SendTextDialog(
            peerName = peer.name,
            strings = strings,
            onDismiss = { targetPeerForText = null },
            onSend = { msg ->
                EngineHolder.sendText(peer.id, msg)
                targetPeerForText = null
            }
        )
    }

    if (showQrDialog) {
        val primaryEndpoint = state.flowAddresses.firstOrNull() ?: ""
        val qrBmp = remember(primaryEndpoint) {
            if (primaryEndpoint.isNotBlank()) QrHelpers.generateQrBitmap("argon-flow://$primaryEndpoint") else null
        }
        AlertDialog(
            containerColor = ArgonSurface,
            onDismissRequest = { showQrDialog = false },
            title = { Text("argon-flow/2 QR", color = ArgonTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    qrBmp?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR",
                            modifier = Modifier.size(200.dp)
                        )
                    }
                    Text(primaryEndpoint, color = ArgonTextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) { Text(strings.dismiss, color = ArgonPrimary) }
            }
        )
    }
}
