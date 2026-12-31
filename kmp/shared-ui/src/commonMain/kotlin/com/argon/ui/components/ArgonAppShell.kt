package com.argon.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.argon.core.format.formatSpeed
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.MainTab
import com.argon.core.model.StatusNotice
import com.argon.ui.theme.ArgonBackground
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSidebar
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonSurfaceHover
import com.argon.ui.theme.ArgonText

private val DESKTOP_BREAKPOINT = 900.dp

/**
 * Adaptive root navigation shell:
 * - Desktop (`width >= 900.dp`): fixed `232.dp` `SidebarRail` + `58.dp` `Topbar`
 * - Mobile (`width < 900.dp`): compact header + floating bottom `FloatingNavBar`
 */
@Composable
fun ArgonAppShell(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    strings: ArgonStrings,
    isArabic: Boolean,
    taskCount: Int = 0,
    activeCount: Int = 0,
    totalSpeedBytesPerSec: Double = 0.0,
    speedHistory: List<Double> = emptyList(),
    speedLimitBytesPerSec: Long = 0L,
    engineReady: Boolean = true,
    flowBadgeCount: Int = 0,
    settingsUpdateBadge: Boolean = false,
    statusNotice: StatusNotice? = null,
    onDismissNotice: () -> Unit = {},
    onApplySpeedLimit: (Long) -> Unit = {},
    onOpenCommandPalette: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable (isCompact: Boolean) -> Unit,
) {
    Surface(
        color = ArgonBackground,
        modifier = modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            val isCompact = maxWidth < DESKTOP_BREAKPOINT
            val viewTitle = tabTitle(currentTab, strings)

            if (isCompact) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp),
                    ) {
                        MobileCompactHeader(
                            activeCount = activeCount,
                            totalSpeedBytesPerSec = totalSpeedBytesPerSec,
                            speedHistory = speedHistory,
                            engineReady = engineReady,
                            strings = strings,
                        )
                        if (statusNotice != null) {
                            StatusBanner(
                                text = statusNotice.message,
                                isError = statusNotice.isError,
                                dismissLabel = strings.close,
                                onDismiss = onDismissNotice,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            content(true)
                        }
                    }

                    FloatingNavBar(
                        currentTab = currentTab,
                        strings = strings,
                        flowBadgeCount = flowBadgeCount,
                        settingsUpdateBadge = settingsUpdateBadge,
                        onSelectTab = onSelectTab,
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    SidebarRail(
                        currentTab = currentTab,
                        onSelectTab = onSelectTab,
                        strings = strings,
                        isArabic = isArabic,
                        engineReady = engineReady,
                        flowBadgeCount = flowBadgeCount,
                        settingsUpdateBadge = settingsUpdateBadge,
                    )
                    VerticalDivider(thickness = 1.dp, color = ArgonBorder)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(ArgonBackground),
                    ) {
                        DesktopTopbar(
                            viewTitle = viewTitle,
                            currentTab = currentTab,
                            taskCount = taskCount,
                            activeCount = activeCount,
                            totalSpeedBytesPerSec = totalSpeedBytesPerSec,
                            speedHistory = speedHistory,
                            speedLimitBytesPerSec = speedLimitBytesPerSec,
                            strings = strings,
                            isArabic = isArabic,
                            onApplySpeedLimit = onApplySpeedLimit,
                            onOpenCommandPalette = onOpenCommandPalette,
                        )
                        HorizontalDivider(thickness = 1.dp, color = ArgonBorder)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 20.dp),
                        ) {
                            if (statusNotice != null) {
                                StatusBanner(
                                    text = statusNotice.message,
                                    isError = statusNotice.isError,
                                    dismissLabel = strings.close,
                                    onDismiss = onDismissNotice,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                content(false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarRail(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    strings: ArgonStrings,
    isArabic: Boolean,
    engineReady: Boolean,
    flowBadgeCount: Int,
    settingsUpdateBadge: Boolean,
) {
    Column(
        modifier = Modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(ArgonSidebar)
            .padding(horizontal = 12.dp, vertical = 18.dp),
    ) {
        // Wordmark only: Latin ARGON, letterSpacing 1.6.sp, Bold, no box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            ArgonLtrText(
                text = "ARGON",
                color = ArgonPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    letterSpacing = 1.6.sp,
                ),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Main navigation
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SidebarNavItem(
                label = strings.tabDownloads,
                icon = Icons.Default.Download,
                selected = currentTab == MainTab.DOWNLOADS,
                onClick = { onSelectTab(MainTab.DOWNLOADS) },
            )
            SidebarNavItem(
                label = strings.tabFlow,
                icon = Icons.Default.Share,
                selected = currentTab == MainTab.FLOW,
                showBadge = flowBadgeCount > 0,
                onClick = { onSelectTab(MainTab.FLOW) },
            )
            SidebarNavItem(
                label = strings.tabHistory,
                icon = Icons.Default.History,
                selected = currentTab == MainTab.HISTORY,
                onClick = { onSelectTab(MainTab.HISTORY) },
            )
            SidebarNavItem(
                label = strings.tabBrowser,
                icon = Icons.Default.Extension,
                selected = currentTab == MainTab.BROWSER,
                onClick = { onSelectTab(MainTab.BROWSER) },
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        HorizontalDivider(
            thickness = 1.dp,
            color = ArgonBorder,
            modifier = Modifier.padding(vertical = 10.dp),
        )

        SidebarNavItem(
            label = strings.tabSettings,
            icon = Icons.Default.Settings,
            selected = currentTab == MainTab.SETTINGS,
            showBadge = settingsUpdateBadge,
            onClick = { onSelectTab(MainTab.SETTINGS) },
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Monochrome engine status dot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (engineReady) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ArgonPrimary),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ArgonSubtle, CircleShape),
                )
            }
            Text(
                text = if (engineReady) {
                    if (isArabic) "المحرك جاهز" else "Engine ready"
                } else {
                    if (isArabic) "جارٍ التهيئة…" else "Starting engine…"
                },
                style = MaterialTheme.typography.labelSmall,
                color = ArgonSubtle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> ArgonSurface
            hovered -> ArgonSurfaceHover
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "sidebarItemBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> ArgonText
            hovered -> ArgonText
            else -> ArgonMuted
        },
        animationSpec = tween(140),
        label = "sidebarItemContent",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 2.5.dp active indicator bar at start edge
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) ArgonPrimary else Color.Transparent),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ArgonPrimary else contentColor,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ArgonPrimary),
                )
            }
        }
    }
}

@Composable
private fun DesktopTopbar(
    viewTitle: String,
    currentTab: MainTab,
    taskCount: Int,
    activeCount: Int,
    totalSpeedBytesPerSec: Double,
    speedHistory: List<Double>,
    speedLimitBytesPerSec: Long,
    strings: ArgonStrings,
    isArabic: Boolean,
    onApplySpeedLimit: (Long) -> Unit,
    onOpenCommandPalette: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(ArgonBackground)
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Title + count badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = viewTitle,
                style = MaterialTheme.typography.titleMedium,
                color = ArgonText,
                fontWeight = FontWeight.SemiBold,
            )
            if (currentTab == MainTab.DOWNLOADS && taskCount > 0) {
                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                ) {
                    ArgonLtrText(
                        text = taskCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonMuted,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }

        // Live speed capsule + SpeedLimitPopover trigger + Ctrl+K palette trigger
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = if (activeCount > 0) ArgonSurface else ArgonPanel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (activeCount > 0) ArgonBorderStrong else ArgonBorder,
                ),
                modifier = Modifier.height(34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (activeCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ArgonPrimary),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .border(1.dp, ArgonSubtle, CircleShape),
                        )
                    }
                    if (totalSpeedBytesPerSec > 0.0) {
                        ThroughputSparkline(
                            history = speedHistory,
                            width = 48.dp,
                            height = 16.dp,
                            showBaseline = false,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = if (activeCount > 0) ArgonPrimary else ArgonSubtle,
                        modifier = Modifier.size(13.dp),
                    )
                    ArgonLtrText(
                        text = formatSpeed(totalSpeedBytesPerSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeCount > 0) ArgonText else ArgonMuted,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            SpeedLimitControl(
                currentLimitBytesPerSec = speedLimitBytesPerSec,
                strings = strings,
                isArabic = isArabic,
                onApplyLimit = onApplySpeedLimit,
            )

            // Ctrl+K Command Palette trigger
            val paletteInteraction = remember { MutableInteractionSource() }
            val paletteHovered by paletteInteraction.collectIsHoveredAsState()
            Surface(
                color = if (paletteHovered) ArgonSurfaceHover else ArgonPanel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (paletteHovered) ArgonBorderStrong else ArgonBorder,
                ),
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .hoverable(paletteInteraction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = paletteInteraction,
                        indication = null,
                        onClick = onOpenCommandPalette,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ArgonMuted,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (isArabic) "أوامر" else "Commands",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArgonMuted,
                    )
                    ArgonKeycap(label = "Ctrl+K")
                }
            }
        }
    }
}

@Composable
private fun MobileCompactHeader(
    activeCount: Int,
    totalSpeedBytesPerSec: Double,
    speedHistory: List<Double>,
    engineReady: Boolean,
    strings: ArgonStrings,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ArgonLtrText(
            text = "ARGON",
            color = ArgonPrimary,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 19.sp,
                letterSpacing = 1.6.sp,
            ),
        )

        if (!engineReady || activeCount > 0) {
            Surface(
                color = if (activeCount > 0) ArgonSurface else ArgonPanel,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (activeCount > 0) ArgonBorderStrong else ArgonBorder,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (engineReady) ArgonPrimary else ArgonSubtle),
                    )
                    if (activeCount > 0 && speedHistory.size >= 2) {
                        ThroughputSparkline(
                            history = speedHistory,
                            width = 34.dp,
                            height = 12.dp,
                            showBaseline = false,
                        )
                    }
                    if (totalSpeedBytesPerSec > 0.0) {
                        ArgonLtrText(
                            text = formatSpeed(totalSpeedBytesPerSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonText,
                        )
                    } else if (activeCount > 0) {
                        ArgonLtrText(
                            text = "$activeCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonText,
                        )
                    } else {
                        Text(
                            text = strings.statusQueued,
                            style = MaterialTheme.typography.labelSmall,
                            color = ArgonMuted,
                        )
                    }
                }
            }
        }
    }
}

private fun tabTitle(tab: MainTab, strings: ArgonStrings): String = when (tab) {
    MainTab.DOWNLOADS -> strings.tabDownloads
    MainTab.FLOW -> strings.tabFlow
    MainTab.HISTORY -> strings.tabHistory
    MainTab.BROWSER -> strings.tabBrowser
    MainTab.SETTINGS -> strings.tabSettings
}
