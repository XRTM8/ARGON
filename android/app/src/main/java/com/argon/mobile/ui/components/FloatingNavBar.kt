package com.argon.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.ArgonAccent
import com.argon.mobile.ui.theme.ArgonBackground
import com.argon.mobile.ui.theme.ArgonBorderStrong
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
    onReselectTab: (ArgonTab) -> Unit = {},
    onLongPressDownloads: () -> Unit = {},
) {
    val view = LocalView.current
    val bg = ArgonBackground
    val layoutDirection = LocalLayoutDirection.current
    val tabs = remember(strings, flowBadgeCount, settingsUpdateBadge) {
        listOf(
            Triple(ArgonTab.DOWNLOADS, strings.tabDownloads, Icons.Default.Download to false),
            Triple(ArgonTab.FLOW, strings.tabFlow, Icons.Default.Share to (flowBadgeCount > 0)),
            Triple(ArgonTab.SETTINGS, strings.tabSettings, Icons.Default.Settings to settingsUpdateBadge),
        )
    }
    val selectedIndex = currentTab.ordinal.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "navCapsuleIndex"
    )

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0f),
                    0.48f to bg.copy(alpha = 0.78f),
                    1f to bg
                )
            )
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)
    ) {
        Surface(
            color = ArgonSurface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, ArgonBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(4.dp)
            ) {
                val tabWidth = maxWidth / tabs.size
                val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
                val rtlSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f

                // GPU-composited sliding capsule indicator
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = animatedIndex * tabWidthPx * rtlSign
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(ArgonAccent.copy(alpha = 0.14f))
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth().fillMaxHeight()
                    ) {}
                }

                Row(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { (tab, label, iconAndBadge) ->
                        val (icon, showBadge) = iconAndBadge
                        NavPillItem(
                            label = label,
                            icon = icon,
                            selected = currentTab == tab,
                            showBadge = showBadge,
                            onClick = {
                                view.performCrispTick()
                                if (currentTab == tab) {
                                    onReselectTab(tab)
                                } else {
                                    onSelectTab(tab)
                                }
                            },
                            onLongClick = if (tab == ArgonTab.DOWNLOADS) {
                                {
                                    view.performCrispTick()
                                    onLongPressDownloads()
                                }
                            } else null,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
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
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) ArgonTextPrimary else ArgonTextSecondary,
        label = "navPillContent"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) ArgonAccent else ArgonTextSecondary,
        label = "navPillIcon"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BadgedBox(
            badge = {
                if (showBadge) {
                    Badge(containerColor = ArgonAccent)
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}
