package com.argon.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.ArgonAccent
import com.argon.mobile.ui.theme.ArgonBackground
import com.argon.mobile.ui.theme.ArgonBorder
import com.argon.mobile.ui.theme.ArgonBorderTop
import com.argon.mobile.ui.theme.ArgonSurface
import com.argon.mobile.ui.theme.ArgonTextPrimary
import com.argon.mobile.ui.theme.ArgonTextSecondary

enum class ArgonTab { DOWNLOADS, FLOW, SETTINGS }

@Composable
fun BoxScope.FloatingNavBar(
    currentTab: ArgonTab,
    strings: UiStrings,
    flowBadgeCount: Int,
    settingsUpdateBadge: Boolean,
    onSelectTab: (ArgonTab) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ArgonBackground.copy(alpha = 0.85f),
                        ArgonBackground
                    )
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Surface(
            color = ArgonSurface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(listOf(ArgonBorderTop, ArgonBorder))
            ),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavPillItem(
                    label = strings.tabDownloads,
                    icon = Icons.Default.Download,
                    selected = currentTab == ArgonTab.DOWNLOADS,
                    onClick = {
                        if (currentTab != ArgonTab.DOWNLOADS) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(ArgonTab.DOWNLOADS)
                    },
                    modifier = Modifier.weight(1f)
                )
                NavPillItem(
                    label = strings.tabFlow,
                    icon = Icons.Default.Share,
                    selected = currentTab == ArgonTab.FLOW,
                    showBadge = flowBadgeCount > 0,
                    onClick = {
                        if (currentTab != ArgonTab.FLOW) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(ArgonTab.FLOW)
                    },
                    modifier = Modifier.weight(1f)
                )
                NavPillItem(
                    label = strings.tabSettings,
                    icon = Icons.Default.Settings,
                    selected = currentTab == ArgonTab.SETTINGS,
                    showBadge = settingsUpdateBadge,
                    onClick = {
                        if (currentTab != ArgonTab.SETTINGS) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(ArgonTab.SETTINGS)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) ArgonAccent.copy(alpha = 0.14f) else Color.Transparent,
        label = "navPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) ArgonTextPrimary else ArgonTextSecondary,
        label = "navPillContent"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) ArgonAccent else ArgonTextSecondary,
        label = "navPillIcon"
    )

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(22.dp),
        border = if (selected) BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.28f)) else null,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BadgedBox(
                badge = {
                    if (showBadge) {
                        Badge(
                            containerColor = ArgonAccent
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}
