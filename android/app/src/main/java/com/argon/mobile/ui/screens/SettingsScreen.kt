package com.argon.mobile.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.argon.mobile.EngineHolder
import com.argon.mobile.EngineUiState
import com.argon.mobile.ui.AppLang
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*

@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(state: EngineUiState, strings: UiStrings) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    var ignoringBattery by remember {
        mutableStateOf(pm.isIgnoringBatteryOptimizations(context.packageName))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var maxConc by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.maxConcurrent.toString())
    }
    var defSegs by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.defaultSegments.toString())
    }
    var speedMbps by remember(state.engineSettings) {
        val mbps = state.engineSettings.globalSpeedLimitBytes / (1024.0 * 1024.0)
        mutableStateOf(if (mbps <= 0.0) "0" else String.format("%.1f", mbps))
    }
    var proxyMode by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.proxyMode.ifBlank { "system" })
    }
    var proxyUrl by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.proxyUrl)
    }
    var realDebridKey by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.realDebridApiKey)
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) EngineHolder.setCustomFolderUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            UpdateSectionCard(state = state, strings = strings)
        }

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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    OutlinedButton(
                        onClick = { EngineHolder.toggleLanguage() },
                        border = BorderStroke(1.dp, ArgonBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (state.lang == AppLang.AR) "العربية → EN" else "English → AR",
                            color = ArgonPrimary
                        )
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.wifiOnlyTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        Text(strings.wifiOnlyDesc, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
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
                    Text(strings.batteryTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (ignoringBattery) strings.batteryEnabledDesc else strings.batteryDisabledDesc,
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
                        ) { Text(strings.enableExemption) }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.storageFolderTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Text(
                        state.customFolderUri?.lastPathSegment ?: strings.defaultDownloadsFolder,
                        style = MaterialTheme.typography.bodySmall,
                        color = ArgonTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { folderPicker.launch(null) },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.chooseCustomFolder, color = ArgonPrimary) }

                        if (state.customFolderUri != null) {
                            TextButton(onClick = { EngineHolder.setCustomFolderUri(null) }) {
                                Text(strings.resetDefaultFolder, color = ArgonTextSecondary)
                            }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.engineSettingsTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    OutlinedTextField(
                        value = maxConc,
                        onValueChange = { maxConc = it.filter { c -> c.isDigit() } },
                        label = { Text(strings.maxConcurrentLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = defSegs,
                        onValueChange = { defSegs = it.filter { c -> c.isDigit() } },
                        label = { Text(strings.defaultSegmentsLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = speedMbps,
                        onValueChange = { speedMbps = it },
                        label = { Text(strings.speedLimitMbpsLabel) },
                        placeholder = { Text(strings.unlimitedHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            EngineHolder.updateEngineSettings(
                                maxConcurrent = maxConc.toIntOrNull() ?: 3,
                                defaultSegments = defSegs.toIntOrNull() ?: 8,
                                speedLimitMbps = speedMbps.toDoubleOrNull() ?: 0.0,
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.saveEngineSettings) }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.proxyTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val modes = listOf(
                            "system" to strings.proxyModeSystem,
                            "none" to strings.proxyModeNone,
                            "http" to strings.proxyModeHttp,
                            "socks5" to strings.proxyModeSocks5,
                        )
                        modes.forEach { (modeKey, modeLabel) ->
                            val selected = proxyMode.equals(modeKey, ignoreCase = true)
                            Surface(
                                color = if (selected) ArgonPrimary else ArgonSurfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { proxyMode = modeKey }
                            ) {
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) ArgonOnPrimary else ArgonTextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (proxyMode == "http" || proxyMode == "socks5") {
                        OutlinedTextField(
                            value = proxyUrl,
                            onValueChange = { proxyUrl = it },
                            label = { Text(strings.proxyUrlLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = ArgonBorder)

                    Text(strings.realDebridTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Text(strings.realDebridHint, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
                    OutlinedTextField(
                        value = realDebridKey,
                        onValueChange = { realDebridKey = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            EngineHolder.updateNetworkSettings(
                                proxyMode = proxyMode,
                                proxyUrl = proxyUrl,
                                realDebridApiKey = realDebridKey,
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.saveNetworkSettings) }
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
                    InfoRow(strings.deviceNameLabel, state.deviceName)
                    InfoRow(strings.protocolLabel, "argon-flow/2")
                    InfoRow(strings.versionLabel, "${state.appVersion} (Kotlin + Rust)")
                }
            }
        }

        item {
            val completedCount = state.downloads.count { it.status.equals("Completed", ignoreCase = true) }
            OutlinedButton(
                enabled = completedCount > 0,
                onClick = { EngineHolder.clearCompletedDownloads() },
                border = BorderStroke(1.dp, if (completedCount > 0) ArgonBorder else ArgonSurfaceVariant),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    "${strings.clearCompleted} ($completedCount)",
                    color = if (completedCount > 0) ArgonTextPrimary else ArgonTextSecondary
                )
            }
        }
    }
}

@Composable
private fun UpdateSectionCard(state: EngineUiState, strings: UiStrings) {
    val update = state.availableUpdate
    Surface(
        color = ArgonSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (update != null) ArgonPrimary else ArgonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (update != null) {
                Text(
                    "${strings.updateAvailable}: v${update.version}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ArgonPrimary
                )
                if (update.notes.isNotBlank()) {
                    Text(update.notes, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
                }
                if (state.updateDownloading) {
                    Text("${strings.updateDownloading} ${state.updateDownloadProgress}%", style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary)
                    LinearProgressIndicator(
                        progress = { (state.updateDownloadProgress / 100f).coerceIn(0f, 1f) },
                        color = ArgonPrimary,
                        trackColor = ArgonSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { EngineHolder.downloadAndInstallUpdate() },
                            colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.updateDownloadInstall) }

                        OutlinedButton(
                            onClick = { EngineHolder.ignoreAvailableUpdate() },
                            border = BorderStroke(1.dp, ArgonBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.updateIgnoreVersion, color = ArgonTextSecondary) }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            state.updateChecking -> strings.updateChecking
                            state.updateCheckError != null -> state.updateCheckError
                            state.updateCheckedOnce -> "${strings.updateUpToDate} (v${state.appVersion})"
                            else -> "${strings.versionLabel}: v${state.appVersion}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.updateCheckError != null) ArgonError else ArgonTextSecondary,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    OutlinedButton(
                        enabled = !state.updateChecking,
                        onClick = { EngineHolder.checkForUpdates(force = true) },
                        border = BorderStroke(1.dp, ArgonBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(strings.updateCheckNow, color = ArgonPrimary) }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(value, style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary)
        }
    }
}
