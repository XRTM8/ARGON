package com.argon.ui.flow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.argon.core.diagnostics.ErrorDiagnostics
import com.argon.core.diagnostics.PeerDeviceKind
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.FlowPairingRequest
import com.argon.core.model.FlowPeer
import com.argon.core.model.FlowSnapshot
import com.argon.core.model.FlowTransfer
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.downloads.FlowTransferFeedCard
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import com.argon.ui.theme.LocalArgonIsCompact

/**
 * 4-row non-crushed peer card:
 * Row 1: Device name + connection dot/badge
 * Row 2: IP:Port (LTR isolated)
 * Row 3: Trust state
 * Row 4: Actions (Files / Text / Revoke or Pair)
 */
@Composable
fun FlowPeerCard(
    peer: FlowPeer,
    strings: ArgonStrings,
    isArabic: Boolean,
    onSendFiles: () -> Unit,
    onSendText: () -> Unit,
    onPair: () -> Unit,
    onRevokeTrust: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = remember(peer.name) { ErrorDiagnostics.inferPeerDeviceKind(peer.name) }
    val deviceIcon = when (kind) {
        PeerDeviceKind.PHONE -> Icons.Outlined.PhoneAndroid
        PeerDeviceKind.DESKTOP -> Icons.Outlined.Computer
        PeerDeviceKind.GENERIC -> Icons.Outlined.Devices
    }
    val trustLabel = when {
        peer.trusted -> if (isArabic) "موثوق" else "Trusted"
        peer.isPairingPending -> if (isArabic) "بانتظار الاقتران" else "Pairing pending"
        else -> if (isArabic) "غير مقترن" else "Not paired"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Row 1: Name + online status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(deviceIcon, contentDescription = null, tint = ArgonMuted, modifier = Modifier.size(18.dp))
                    ArgonLtrText(
                        text = peer.name,
                        color = ArgonText,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (peer.online) ArgonPrimary else ArgonSubtle),
                    )
                    Text(
                        text = if (peer.online) strings.online else strings.offline,
                        color = if (peer.online) ArgonText else ArgonSubtle,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            // Row 2: IP:Port isolated LTR
            ArgonLtrText(
                text = peer.address,
                color = ArgonSubtle,
                style = MaterialTheme.typography.labelMedium,
            )

            // Row 3: Trust state
            Text(
                text = trustLabel,
                color = if (peer.trusted) ArgonMuted else ArgonSubtle,
                style = MaterialTheme.typography.labelSmall,
            )

            // Row 4: Action buttons
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (peer.trusted) {
                    OutlinedButton(
                        onClick = onSendFiles,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ArgonBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isArabic) "ملفات" else "Files", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onSendText,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ArgonBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isArabic) "نص" else "Text", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onRevokeTrust,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ArgonBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = null, tint = ArgonDanger, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(strings.revokeTrust, color = ArgonDanger, style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    Button(
                        onClick = onPair,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Text(strings.pair, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun FlowPairingDialog(
    pairing: FlowPairingRequest?,
    deviceName: String,
    listenAddress: String,
    strings: ArgonStrings,
    isArabic: Boolean,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ArgonPanel,
            border = BorderStroke(1.dp, ArgonBorderStrong),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (pairing != null) {
                            if (isArabic) "تأكيد الاقتران" else "Confirm Pairing"
                        } else {
                            strings.showQr
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = ArgonText,
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = ArgonSubtle, modifier = Modifier.size(16.dp))
                    }
                }

                // Monochrome QR frame placeholder paired with exact LAN endpoint
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArgonSurface,
                    border = BorderStroke(1.dp, ArgonBorder),
                    modifier = Modifier.size(160.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = "QR",
                            tint = ArgonPrimary,
                            modifier = Modifier.size(116.dp),
                        )
                    }
                }

                if (pairing != null) {
                    ArgonLtrText(text = pairing.peerName, color = ArgonMuted, style = MaterialTheme.typography.bodySmall)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArgonSurface,
                        border = BorderStroke(1.dp, ArgonBorder),
                    ) {
                        ArgonLtrText(
                            text = pairing.code,
                            color = ArgonPrimary,
                            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 6.sp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onConfirm(false) },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ArgonBorder),
                            modifier = Modifier.weight(1f).height(40.dp),
                        ) {
                            Text(strings.reject, color = ArgonMuted)
                        }
                        Button(
                            onClick = { onConfirm(true) },
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            modifier = Modifier.weight(1f).height(40.dp),
                        ) {
                            Text(strings.confirm)
                        }
                    }
                } else {
                    ArgonLtrText(text = deviceName, color = ArgonText, style = MaterialTheme.typography.titleSmall)
                    ArgonLtrText(text = listenAddress, color = ArgonSubtle, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun FlowScreen(
    snapshot: FlowSnapshot,
    visibleTransfers: List<FlowTransfer>,
    selectedTransferIds: Set<String>,
    strings: ArgonStrings,
    isArabic: Boolean,
    isExpanded: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPairPeer: (String) -> Unit,
    onRevokePeer: (String) -> Unit,
    onSendFiles: (String) -> Unit,
    onSendText: (String, String) -> Unit,
    onConfirmPairing: (String, Boolean) -> Unit,
    onToggleTransferSelect: (String) -> Unit,
    onRemoveSelectedTransfers: () -> Unit,
    onClearFinishedTransfers: () -> Unit,
    onCancelTransfer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCompact = LocalArgonIsCompact.current
    var showQrDialog by remember { mutableStateOf(false) }
    var textTargetPeer by remember { mutableStateOf<FlowPeer?>(null) }
    var draftText by remember { mutableStateOf("") }
    val activePairing = snapshot.pendingPairings.firstOrNull()
    val onlineCount = remember(snapshot.peers) { snapshot.peers.count { it.online } }
    val diagnosis = remember(snapshot.lastError, isArabic) {
        ErrorDiagnostics.diagnoseFlowError(snapshot.lastError, isArabic)
    }

    if (showQrDialog || activePairing != null) {
        FlowPairingDialog(
            pairing = activePairing,
            deviceName = snapshot.deviceName,
            listenAddress = snapshot.listenAddress,
            strings = strings,
            isArabic = isArabic,
            onConfirm = { accept ->
                if (activePairing != null) onConfirmPairing(activePairing.id, accept)
                showQrDialog = false
            },
            onDismiss = { showQrDialog = false },
        )
    }

    if (textTargetPeer != null) {
        val target = textTargetPeer!!
        Dialog(onDismissRequest = { textTargetPeer = null }) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ArgonPanel,
                border = BorderStroke(1.dp, ArgonBorderStrong),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.sendText, style = MaterialTheme.typography.titleMedium, color = ArgonText)
                    ArgonLtrText(text = target.name, color = ArgonMuted, style = MaterialTheme.typography.labelMedium)
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = ArgonInput,
                        border = BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier.fillMaxWidth().height(96.dp),
                    ) {
                        BasicTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ArgonText),
                            cursorBrush = SolidColor(ArgonPrimary),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { textTargetPeer = null },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, ArgonBorder),
                            modifier = Modifier.weight(1f).height(38.dp),
                        ) {
                            Text(strings.cancel, color = ArgonMuted)
                        }
                        Button(
                            onClick = {
                                val cleaned = draftText.trim()
                                if (cleaned.isNotEmpty()) {
                                    onSendText(target.id, cleaned)
                                    draftText = ""
                                    textTargetPeer = null
                                }
                            },
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            modifier = Modifier.weight(1f).height(38.dp),
                        ) {
                            Text(strings.confirm)
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Unified enable card (single switch, no duplicate start button below)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = ArgonPanel,
            border = BorderStroke(1.dp, ArgonBorder),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (snapshot.enabled) ArgonPrimary else ArgonSubtle),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ArgonLtrText(
                            text = snapshot.deviceName,
                            color = ArgonText,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (snapshot.enabled) strings.flowActiveOnLan else strings.flowDisabled,
                            color = if (snapshot.enabled) ArgonMuted else ArgonSubtle,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ArgonLtrText(
                            text = snapshot.listenAddress,
                            color = ArgonSubtle,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text("·", color = ArgonSubtle, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = if (isArabic) "$onlineCount متصل" else "$onlineCount online",
                            color = ArgonMuted,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showQrDialog = true },
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.showQr, style = MaterialTheme.typography.labelMedium)
                }
                Switch(
                    checked = snapshot.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ArgonOnPrimary,
                        checkedTrackColor = ArgonPrimary,
                        uncheckedThumbColor = ArgonMuted,
                        uncheckedTrackColor = ArgonSurface,
                        uncheckedBorderColor = ArgonBorder,
                    ),
                )
            }
        }

        if (diagnosis != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = ArgonDanger.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, ArgonDanger.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(diagnosis.title, color = ArgonDanger, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(diagnosis.detail, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val peersSection: @Composable (Modifier) -> Unit = { secModifier ->
            Column(modifier = secModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.flowDevices, style = MaterialTheme.typography.titleSmall, color = ArgonMuted)
                if (snapshot.peers.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ArgonPanel,
                        border = BorderStroke(1.dp, ArgonBorder),
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد أجهزة مكتشفة حالياً على الشبكة المحلية." else "No devices discovered on your local network yet.",
                            color = ArgonSubtle,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                } else {
                    snapshot.peers.forEach { peer ->
                        FlowPeerCard(
                            peer = peer,
                            strings = strings,
                            isArabic = isArabic,
                            onSendFiles = { onSendFiles(peer.id) },
                            onSendText = { textTargetPeer = peer },
                            onPair = { onPairPeer(peer.id) },
                            onRevokeTrust = { onRevokePeer(peer.id) },
                        )
                    }
                }
            }
        }

        val transfersSection: @Composable (Modifier) -> Unit = { secModifier ->
            Column(modifier = secModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(strings.flowTransfers, style = MaterialTheme.typography.titleSmall, color = ArgonMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (selectedTransferIds.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onRemoveSelectedTransfers,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ArgonBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(strings.removeSelected, color = ArgonDanger, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (visibleTransfers.any { it.isTerminal }) {
                            OutlinedButton(
                                onClick = onClearFinishedTransfers,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ArgonBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(strings.clearFinished, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (visibleTransfers.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ArgonPanel,
                        border = BorderStroke(1.dp, ArgonBorder),
                    ) {
                        Text(
                            text = if (isArabic) "لا توجد تحويلات نشطة أو حديثة." else "No active or recent transfers.",
                            color = ArgonSubtle,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                } else {
                    visibleTransfers.forEach { transfer ->
                        FlowTransferFeedCard(
                            transfer = transfer,
                            selected = transfer.id in selectedTransferIds,
                            strings = strings,
                            isArabic = isArabic,
                            onToggleSelect = { onToggleTransferSelect(transfer.id) },
                            onCancel = { onCancelTransfer(transfer.id) },
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                peersSection(Modifier.weight(1f))
                transfersSection(Modifier.width(360.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = if (isCompact) 96.dp else 16.dp),
            ) {
                item { peersSection(Modifier.fillMaxWidth()) }
                item { HorizontalDivider(color = ArgonBorder) }
                item { transfersSection(Modifier.fillMaxWidth()) }
            }
        }
    }
}
