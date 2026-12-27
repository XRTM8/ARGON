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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import java.util.Locale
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
    var showAdvancedNetwork by remember { mutableStateOf(false) }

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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.themeTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectPill(
                            label = strings.themeDark,
                            selected = state.isDarkTheme,
                            onClick = { if (!state.isDarkTheme) EngineHolder.setDarkTheme(true) }
                        )
                        SelectPill(
                            label = strings.themeLight,
                            selected = !state.isDarkTheme,
                            onClick = { if (state.isDarkTheme) EngineHolder.setDarkTheme(false) }
                        )
                    }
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
                                text = if (speedMbps <= 0.0) strings.unlimitedHint else String.format(Locale.US, "%.1f MB/s", speedMbps),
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
                            label = if (isCustom) String.format(Locale.US, "%.1f MB/s", speedMbps) else "···",
                            selected = isCustom,
                            onClick = { showCustomSpeedDialog = true }
                        )
                    }
                }
            }
        }

        // 4. Advanced (Proxy & Real-Debrid, collapsed by default)
        item {
            SettingsGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvancedNetwork = !showAdvancedNetwork }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.advancedSettingsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary
                    )
                    Icon(
                        imageVector = if (showAdvancedNetwork) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = ArgonTextSecondary
                    )
                }
                if (showAdvancedNetwork) {
                HorizontalDivider(color = ArgonBorder, modifier = Modifier.padding(horizontal = 16.dp))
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
            mutableStateOf(if (speedMbps <= 0.0) "" else String.format(Locale.US, "%.1f", speedMbps))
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
