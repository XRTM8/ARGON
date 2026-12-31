package com.argon.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.core.i18n.ArgonStrings
import com.argon.core.model.MainTab
import com.argon.ui.theme.ArgonBackground
import com.argon.ui.theme.ArgonBorderStrong
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText
import kotlin.math.roundToInt

/**
 * Compact mobile floating bottom navigation pill bar with `navigationBarsPadding()`,
 * monochrome sliding capsule indicator, and RTL/LTR direction safety.
 */
@Composable
fun BoxScope.FloatingNavBar(
    currentTab: MainTab,
    strings: ArgonStrings,
    flowBadgeCount: Int = 0,
    settingsUpdateBadge: Boolean = false,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = ArgonBackground
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val navItems = remember(strings, flowBadgeCount, settingsUpdateBadge) {
        listOf(
            NavItemSpec(MainTab.DOWNLOADS, strings.tabDownloads, Icons.Default.Download, false),
            NavItemSpec(MainTab.FLOW, strings.tabFlow, Icons.Default.Share, flowBadgeCount > 0),
            NavItemSpec(MainTab.HISTORY, strings.tabHistory, Icons.Default.History, false),
            NavItemSpec(MainTab.SETTINGS, strings.tabSettings, Icons.Default.Settings, settingsUpdateBadge),
        )
    }

    val activeIdx = navItems.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to bg.copy(alpha = 0.80f),
                    1f to bg,
                ),
            )
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
    ) {
        Surface(
            color = ArgonPanel.copy(alpha = 0.96f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, ArgonBorderStrong),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(4.dp),
            ) {
                val tabWidth = maxWidth / navItems.size
                val targetX = if (layoutDirection == LayoutDirection.Rtl) {
                    maxWidth - tabWidth * (activeIdx + 1)
                } else {
                    tabWidth * activeIdx
                }
                val animatedX by animateDpAsState(
                    targetValue = targetX,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "floatingNavOffset",
                )

                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ArgonBorderStrong),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = with(density) { animatedX.toPx() }.roundToInt(),
                                y = 0,
                            )
                        }
                        .width(tabWidth)
                        .fillMaxHeight(),
                ) {}

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    navItems.forEach { item ->
                        val selected = currentTab == item.tab
                        val tint by animateColorAsState(
                            targetValue = if (selected) ArgonPrimary else ArgonMuted,
                            animationSpec = tween(140),
                            label = "floatingNavTint",
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (selected) ArgonText else ArgonMuted,
                            animationSpec = tween(140),
                            label = "floatingNavText",
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) { onSelectTab(item.tab) }
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(18.dp),
                                )
                                if (item.showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ArgonPrimary),
                                    )
                                }
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector,
    val showBadge: Boolean,
)
