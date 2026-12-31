package com.argon.ui.settings

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.argon.core.format.formatSpeed
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.AppLanguage
import com.argon.core.model.AppSettings
import com.argon.core.model.AppThemeMode
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import com.argon.ui.theme.LocalArgonIsCompact

enum class SettingsSection {
    GENERAL,
    DOWNLOADS,
    MEDIA_TOOLS,
    UPDATES,
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    strings: ArgonStrings,
    isArabic: Boolean,
    isExpanded: Boolean,
    currentVersion: String = "4.0.0-alpha",
    updateProgress: Float = 0f,
    isCheckingUpdates: Boolean = false,
    lastCheckedLabel: String = "--",
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onCheckUpdates: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isCompact = LocalArgonIsCompact.current
    var activeSection by remember { mutableStateOf(SettingsSection.GENERAL) }

    val sections = listOf(
        Triple(SettingsSection.GENERAL, strings.settingsGeneral, Icons.Outlined.Settings),
        Triple(SettingsSection.DOWNLOADS, strings.settingsDownloads, Icons.Outlined.Download),
        Triple(SettingsSection.MEDIA_TOOLS, strings.settingsMediaTools, Icons.Outlined.Movie),
        Triple(SettingsSection.UPDATES, strings.settingsUpdates, Icons.Outlined.SystemUpdate),
    )

    val navContent: @Composable (Modifier) -> Unit = { navMod ->
        Surface(
            modifier = navMod,
            shape = RoundedCornerShape(14.dp),
            color = ArgonPanel,
            border = BorderStroke(1.dp, ArgonBorder),
        ) {
            if (isExpanded) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sections.forEach { (section, label, icon) ->
                        SettingsNavItem(
                            label = label,
                            icon = icon,
                            active = activeSection == section,
                            onClick = { activeSection = section },
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    sections.forEach { (section, label, _) ->
                        val active = activeSection == section
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable { activeSection = section },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ArgonPrimary else ArgonPanel,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) ArgonOnPrimary else ArgonMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val panelContent: @Composable (Modifier) -> Unit = { panelMod ->
        Surface(
            modifier = panelMod,
            shape = RoundedCornerShape(14.dp),
            color = ArgonPanel,
            border = BorderStroke(1.dp, ArgonBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (activeSection) {
                    SettingsSection.GENERAL -> GeneralSettingsContent(settings, strings, isArabic, onUpdateSettings)
                    SettingsSection.DOWNLOADS -> DownloadsSettingsContent(settings, strings, isArabic, onUpdateSettings)
                    SettingsSection.MEDIA_TOOLS -> MediaToolsSettingsContent(settings, isArabic, onUpdateSettings)
                    SettingsSection.UPDATES -> UpdatesSettingsContent(
                        settings = settings,
                        currentVersion = currentVersion,
                        updateProgress = updateProgress,
                        isCheckingUpdates = isCheckingUpdates,
                        lastCheckedLabel = lastCheckedLabel,
                        isArabic = isArabic,
                        onUpdateSettings = onUpdateSettings,
                        onCheckUpdates = onCheckUpdates,
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                navContent(Modifier.width(220.dp))
                panelContent(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (isCompact) 128.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                navContent(Modifier.fillMaxWidth())
                panelContent(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SettingsNavItem(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (active) ArgonSurface else ArgonPanel,
        border = if (active) BorderStroke(1.dp, ArgonBorder) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) ArgonPrimary else ArgonMuted,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                color = if (active) ArgonText else ArgonMuted,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun GeneralSettingsContent(
    settings: AppSettings,
    strings: ArgonStrings,
    isArabic: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    Text(strings.settingsGeneral, style = MaterialTheme.typography.titleMedium, color = ArgonText)
    HorizontalDivider(color = ArgonBorder)

    SettingsTextFieldRow(
        label = strings.downloadFolderLabel,
        value = settings.downloadDirectory,
        onValueChange = { path -> onUpdateSettings { it.copy(downloadDirectory = path) } },
    )

    SettingsRow(label = strings.themeLabel) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                AppThemeMode.DARK to if (isArabic) "داكن" else "Dark",
                AppThemeMode.LIGHT to if (isArabic) "فاتح" else "Light",
                AppThemeMode.SYSTEM to if (isArabic) "النظام" else "System",
            ).forEach { (mode, label) ->
                SettingsChip(
                    label = label,
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                )
            }
        }
    }

    SettingsRow(label = strings.languageLabel) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsChip(
                label = "العربية",
                selected = settings.language == AppLanguage.AR,
                onClick = { onUpdateSettings { it.copy(language = AppLanguage.AR) } },
            )
            SettingsChip(
                label = "English",
                selected = settings.language == AppLanguage.EN,
                onClick = { onUpdateSettings { it.copy(language = AppLanguage.EN) } },
            )
        }
    }

    SettingsToggleRow(
        label = if (isArabic) "إشعارات النظام" else "System notifications",
        checked = settings.notificationsEnabled,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(notificationsEnabled = checked) } },
    )
    SettingsToggleRow(
        label = strings.clipboardWatcherLabel,
        checked = settings.clipboardWatcherEnabled,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(clipboardWatcherEnabled = checked) } },
    )
    SettingsToggleRow(
        label = strings.autostartLabel,
        checked = settings.autostartEnabled,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(autostartEnabled = checked) } },
    )
}

@Composable
private fun DownloadsSettingsContent(
    settings: AppSettings,
    strings: ArgonStrings,
    isArabic: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    Text(strings.settingsDownloads, style = MaterialTheme.typography.titleMedium, color = ArgonText)
    HorizontalDivider(color = ArgonBorder)

    SettingsRow(label = strings.maxConcurrentLabel) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 3, 5, 8).forEach { count ->
                SettingsChip(
                    label = count.toString(),
                    selected = settings.maxConcurrentDownloads == count,
                    onClick = { onUpdateSettings { it.copy(maxConcurrentDownloads = count) } },
                )
            }
        }
    }

    SettingsRow(label = strings.defaultSegmentsLabel) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 4, 8, 16).forEach { count ->
                SettingsChip(
                    label = count.toString(),
                    selected = settings.defaultSegments == count,
                    onClick = { onUpdateSettings { it.copy(defaultSegments = count) } },
                )
            }
        }
    }

    SettingsRow(label = strings.speedLimit) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArgonLtrText(
                text = if (settings.speedLimitBytesPerSec > 0L) formatSpeed(settings.speedLimitBytesPerSec) else strings.unlimited,
                color = ArgonText,
                style = MaterialTheme.typography.labelMedium,
            )
            OutlinedButton(
                onClick = { onUpdateSettings { it.copy(speedLimitBytesPerSec = 0L) } },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp),
            ) {
                Text(strings.unlimited, color = ArgonMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    SettingsToggleRow(
        label = strings.wifiOnlyLabel,
        checked = settings.wifiOnly,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(wifiOnly = checked) } },
    )
    SettingsToggleRow(
        label = if (isArabic) "قبول تلقائي من أجهزة Flow الموثوقة" else "Auto-accept from trusted Flow peers",
        checked = settings.flowAutoAcceptTrusted,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(flowAutoAcceptTrusted = checked) } },
    )
}

@Composable
private fun MediaToolsSettingsContent(
    settings: AppSettings,
    isArabic: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    Text(
        text = if (isArabic) "أدوات الوسائط" else "Media Tools",
        style = MaterialTheme.typography.titleMedium,
        color = ArgonText,
    )
    HorizontalDivider(color = ArgonBorder)

    SettingsTextFieldRow(
        label = "yt-dlp",
        value = settings.ytDlpPath,
        onValueChange = { value -> onUpdateSettings { it.copy(ytDlpPath = value) } },
    )
    SettingsTextFieldRow(
        label = "FFmpeg",
        value = settings.ffmpegPath,
        onValueChange = { value -> onUpdateSettings { it.copy(ffmpegPath = value) } },
    )
    SettingsRow(label = "cookies.txt") {
        ArgonLtrText(
            text = if (isArabic) "اختياري" else "Optional",
            color = ArgonSubtle,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun UpdatesSettingsContent(
    settings: AppSettings,
    currentVersion: String,
    updateProgress: Float,
    isCheckingUpdates: Boolean,
    lastCheckedLabel: String,
    isArabic: Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onCheckUpdates: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = updateProgress.coerceIn(0f, 1f),
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "updateProgressBar",
    )

    Text(
        text = if (isArabic) "التحديثات" else "Updates",
        style = MaterialTheme.typography.titleMedium,
        color = ArgonText,
    )
    HorizontalDivider(color = ArgonBorder)

    SettingsRow(label = if (isArabic) "الإصدار الحالي" else "Current version") {
        ArgonLtrText(text = currentVersion, color = ArgonText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
    SettingsRow(label = if (isArabic) "آخر فحص" else "Last checked") {
        ArgonLtrText(text = lastCheckedLabel, color = ArgonSubtle, style = MaterialTheme.typography.labelMedium)
    }
    SettingsToggleRow(
        label = if (isArabic) "فحص تلقائي للتحديثات" else "Check for updates automatically",
        checked = settings.checkUpdatesAutomatically,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(checkUpdatesAutomatically = checked) } },
    )

    if (updateProgress > 0f) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(ArgonSurface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(ArgonPrimary),
                )
            }
            ArgonLtrText(
                text = "${(animatedProgress * 100f).toInt()}%",
                color = ArgonSubtle,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }

    Button(
        onClick = onCheckUpdates,
        enabled = !isCheckingUpdates,
        shape = RoundedCornerShape(9.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
        modifier = Modifier.height(38.dp).pointerHoverIcon(PointerIcon.Hand),
    ) {
        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (isArabic) "فحص الآن" else "Check Now",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SettingsRow(
    label: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = ArgonText, style = MaterialTheme.typography.bodyMedium)
        trailing()
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsRow(label = label) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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

@Composable
private fun SettingsTextFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, color = ArgonMuted, style = MaterialTheme.typography.labelMedium)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(9.dp),
            color = ArgonInput,
            border = BorderStroke(1.dp, ArgonBorder),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = ArgonText,
                    fontFeatureSettings = "tnum",
                ),
                cursorBrush = SolidColor(ArgonPrimary),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) ArgonPrimary else ArgonSurface,
        border = BorderStroke(1.dp, if (selected) ArgonPrimary else ArgonBorder),
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) ArgonOnPrimary else ArgonText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}
