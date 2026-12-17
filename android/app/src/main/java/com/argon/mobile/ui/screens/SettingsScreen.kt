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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.argon.mobile.EngineHolder
import com.argon.mobile.EngineUiState
import com.argon.mobile.ui.AppLang
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*
import kotlin.math.abs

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
        mutableIntStateOf(state.engineSettings.maxConcurrent.coerceIn(1, 16))
    }
    var defSegs by remember(state.engineSettings) {
        mutableIntStateOf(state.engineSettings.defaultSegments.coerceIn(1, 16))
    }
    var speedMbps by remember(state.engineSettings) {
        mutableDoubleStateOf(state.engineSettings.globalSpeedLimitBytes / (1024.0 * 1024.0))
    }
    var showCustomSpeedDialog by remember { mutableStateOf(false) }

    var proxyMode by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.proxyMode.ifBlank { "system" })
    }
    var proxyUrl by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.proxyUrl)
    }
    var realDebridKey by remember(state.engineSettings) {
        mutableStateOf(state.engineSettings.realDebridApiKey)
    }
    var showApiKey by remember { mutableStateOf(false) }

    val networkDirty = proxyMode != state.engineSettings.proxyMode.ifBlank { "system" } ||
        proxyUrl != state.engineSettings.proxyUrl ||
        realDebridKey != state.engineSettings.realDebridApiKey

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) EngineHolder.setCustomFolderUri(uri)
    }

    fun persistEngine(conc: Int = maxConc, segs: Int = defSegs, speed: Double = speedMbps) {
        EngineHolder.updateEngineSettings(
            maxConcurrent = conc,
            defaultSegments = segs,
            speedLimitMbps = speed,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. General: Language & Updates
        item {
            SettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.languageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary
                    )
                    LanguageSegmentedPill(
                        currentLang = state.lang,
                        onToggle = { target ->
                            if (state.lang != target) EngineHolder.toggleLanguage()
                        }
                    )
                }

                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))

                UpdateSectionRow(state = state, strings = strings)
            }
        }

        // 2. System & Storage
        item {
            SettingsGroup(title = strings.settingsGroupSystem) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(strings.wifiOnlyTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        Text(strings.wifiOnlyDesc, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
                    }
                    Switch(
                        checked = state.wifiOnly,
                        onCheckedChange = { EngineHolder.setWifiOnly(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ArgonOnAccent,
                            checkedTrackColor = ArgonAccent,
                            uncheckedThumbColor = ArgonTextSecondary,
                            uncheckedTrackColor = ArgonSurfaceVariant,
                            uncheckedBorderColor = ArgonBorder
                        )
                    )
                }

                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(strings.batteryTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        Text(
                            text = if (ignoringBattery) strings.batteryEnabledDesc else strings.batteryDisabledDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ignoringBattery) ArgonSuccess else ArgonTextSecondary
                        )
                    }
                    if (!ignoringBattery) {
                        Surface(
                            color = ArgonSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { EngineHolder.showInfo(it.localizedMessage ?: "Unable to open battery settings") }
                                    ignoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
                                }
                        ) {
                            Text(
                                text = strings.enableExemption,
                                style = MaterialTheme.typography.labelMedium,
                                color = ArgonTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(strings.storageFolderTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        Text(
                            text = state.customFolderUri?.lastPathSegment ?: strings.defaultDownloadsFolder,
                            style = MaterialTheme.typography.bodySmall,
                            color = ArgonTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.customFolderUri != null) {
                            TextButton(onClick = { EngineHolder.setCustomFolderUri(null) }) {
                                Text(strings.resetDefaultFolder, style = MaterialTheme.typography.labelMedium, color = ArgonTextSecondary)
                            }
                        }
                        TextButton(onClick = { folderPicker.launch(null) }) {
                            Text(strings.chooseCustomFolder, style = MaterialTheme.typography.labelMedium, color = ArgonAccent)
                        }
                    }
                }
            }
        }

        // 3. Engine (instant-save steppers & speed presets)
        item {
            SettingsGroup(title = strings.engineSettingsTitle) {
                StepperSettingRow(
                    label = strings.maxConcurrentLabel,
                    value = maxConc,
                    range = 1..16,
                    onValueChange = { next ->
                        maxConc = next
                        persistEngine(conc = next)
                    }
                )

                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))

                StepperSettingRow(
                    label = strings.defaultSegmentsLabel,
                    value = defSegs,
                    range = 1..16,
                    onValueChange = { next ->
                        defSegs = next
                        persistEngine(segs = next)
                    }
                )

                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.speedLimitMbpsLabel, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = if (speedMbps <= 0.0) strings.unlimitedHint else String.format("%.1f MB/s", speedMbps),
                                style = MaterialTheme.typography.labelMedium,
                                color = ArgonTextSecondary
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val presets = listOf(
                            0.0 to strings.unlimitedHint,
                            2.0 to "2 MB/s",
                            5.0 to "5 MB/s",
                            10.0 to "10 MB/s"
                        )
                        presets.forEach { (value, label) ->
                            val selected = abs(speedMbps - value) < 0.05
                            SelectPill(
                                label = label,
                                selected = selected,
                                onClick = {
                                    speedMbps = value
                                    persistEngine(speed = value)
                                }
                            )
                        }
                        val isCustom = presets.none { abs(speedMbps - it.first) < 0.05 }
                        SelectPill(
                            label = if (isCustom) String.format("%.1f MB/s", speedMbps) else "···",
                            selected = isCustom,
                            onClick = { showCustomSpeedDialog = true }
                        )
                    }
                }
            }
        }

        // 4. Network & Real-Debrid
        item {
            SettingsGroup(title = strings.settingsGroupNetwork) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.proxyTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            SelectPill(
                                label = modeLabel,
                                selected = proxyMode.equals(modeKey, ignoreCase = true),
                                onClick = {
                                    proxyMode = modeKey
                                    if (modeKey == "system" || modeKey == "none") {
                                        EngineHolder.updateNetworkSettings(
                                            proxyMode = modeKey,
                                            proxyUrl = proxyUrl,
                                            realDebridApiKey = realDebridKey,
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (proxyMode == "http" || proxyMode == "socks5") {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            TextField(
                                value = proxyUrl,
                                onValueChange = { proxyUrl = it },
                                placeholder = { Text(strings.proxyUrlLabel, color = ArgonTextSecondary) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedContainerColor = ArgonSurfaceVariant,
                                    unfocusedContainerColor = ArgonSurfaceVariant,
                                    focusedTextColor = ArgonTextPrimary,
                                    unfocusedTextColor = ArgonTextPrimary,
                                    cursorColor = ArgonAccent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(vertical = 2.dp))

                    Text(strings.realDebridTitle, style = MaterialTheme.typography.titleSmall, color = ArgonTextPrimary)
                    Text(strings.realDebridHint, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        TextField(
                            value = realDebridKey,
                            onValueChange = { realDebridKey = it },
                            placeholder = { Text("API Key", color = ArgonTextSecondary) },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = ArgonTextSecondary
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedContainerColor = ArgonSurfaceVariant,
                                unfocusedContainerColor = ArgonSurfaceVariant,
                                focusedTextColor = ArgonTextPrimary,
                                unfocusedTextColor = ArgonTextPrimary,
                                cursorColor = ArgonAccent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (networkDirty) {
                        Button(
                            onClick = {
                                EngineHolder.updateNetworkSettings(
                                    proxyMode = proxyMode,
                                    proxyUrl = proxyUrl,
                                    realDebridApiKey = realDebridKey,
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArgonAccent,
                                contentColor = ArgonOnAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text(strings.saveNetworkSettings, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 5. About
        item {
            val brand = android.os.Build.BRAND?.replaceFirstChar { it.uppercase() }.orEmpty()
            val friendlyDevice = if (brand.isNotBlank() && !state.deviceName.contains(brand, ignoreCase = true)) {
                "$brand ${state.deviceName}"
            } else {
                state.deviceName
            }
            SettingsGroup(title = strings.settingsGroupAbout) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoRow(strings.versionLabel, "v${state.appVersion}")
                    InfoRow(strings.protocolLabel, "argon-flow/2")
                    InfoRow(strings.deviceNameLabel, friendlyDevice)
                }
            }
        }
    }

    if (showCustomSpeedDialog) {
        var speedText by remember {
            mutableStateOf(if (speedMbps <= 0.0) "" else String.format("%.1f", speedMbps))
        }
        AlertDialog(
            onDismissRequest = { showCustomSpeedDialog = false },
            containerColor = ArgonSurface,
            title = { Text(strings.speedLimitMbpsLabel, color = ArgonTextPrimary) },
            text = {
                TextField(
                    value = speedText,
                    onValueChange = { speedText = it },
                    placeholder = { Text(strings.unlimitedHint, color = ArgonTextSecondary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = ArgonSurfaceVariant,
                        unfocusedContainerColor = ArgonSurfaceVariant,
                        focusedTextColor = ArgonTextPrimary,
                        unfocusedTextColor = ArgonTextPrimary,
                        cursorColor = ArgonAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = (speedText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        speedMbps = parsed
                        persistEngine(speed = parsed)
                        showCustomSpeedDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent)
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSpeedDialog = false }) {
                    Text(strings.cancel, color = ArgonTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = ArgonTextSecondary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
        Surface(
            color = ArgonSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun LanguageSegmentedPill(
    currentLang: AppLang,
    onToggle: (AppLang) -> Unit
) {
    Surface(
        color = ArgonSurfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(AppLang.AR to "العربية", AppLang.EN to "EN").forEach { (lang, label) ->
                val selected = currentLang == lang
                Surface(
                    color = if (selected) ArgonSurfaceElevated else Color.Transparent,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onToggle(lang) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperSettingRow(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = ArgonTextPrimary,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StepperButton(
                icon = Icons.Default.Remove,
                enabled = value > range.first,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange((value - 1).coerceIn(range))
                }
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ArgonTextPrimary,
                modifier = Modifier.widthIn(min = 24.dp),
                textAlign = TextAlign.Center
            )
            StepperButton(
                icon = Icons.Default.Add,
                enabled = value < range.last,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange((value + 1).coerceIn(range))
                }
            )
        }
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (enabled) ArgonSurfaceVariant else ArgonSurfaceVariant.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) ArgonTextPrimary else ArgonTextMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun UpdateSectionRow(state: EngineUiState, strings: UiStrings) {
    val update = state.availableUpdate
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (update != null) {
            Text(
                "${strings.updateAvailable}: v${update.version}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ArgonAccent
            )
            if (update.notes.isNotBlank()) {
                Text(update.notes, style = MaterialTheme.typography.bodySmall, color = ArgonTextSecondary)
            }
            if (state.updateDownloading) {
                Text("${strings.updateDownloading} ${state.updateDownloadProgress}%", style = MaterialTheme.typography.bodySmall, color = ArgonTextPrimary)
                LinearProgressIndicator(
                    progress = { (state.updateDownloadProgress / 100f).coerceIn(0f, 1f) },
                    color = ArgonAccent,
                    trackColor = ArgonSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp))
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { EngineHolder.downloadAndInstallUpdate() },
                        colors = ButtonDefaults.buttonColors(containerColor = ArgonAccent, contentColor = ArgonOnAccent),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(strings.updateDownloadInstall) }

                    TextButton(onClick = { EngineHolder.ignoreAvailableUpdate() }) {
                        Text(strings.updateIgnoreVersion, color = ArgonTextSecondary)
                    }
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
                        state.updateCheckedOnce -> strings.updateUpToDate
                        else -> strings.appUpdatesTitle
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.updateCheckError != null) ArgonError else ArgonTextSecondary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                TextButton(
                    enabled = !state.updateChecking,
                    onClick = { EngineHolder.checkForUpdates(force = true) }
                ) {
                    Text(strings.updateCheckNow, style = MaterialTheme.typography.labelMedium, color = ArgonAccent)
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
