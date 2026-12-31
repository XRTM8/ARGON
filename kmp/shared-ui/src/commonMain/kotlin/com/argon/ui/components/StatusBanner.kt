package com.argon.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonText
import kotlinx.coroutines.delay

/**
 * Monochrome status banner with empty-text / bare `"✓"` guard
 * and automatic 3s dismissal for non-error notices.
 */
@Composable
fun StatusBanner(
    text: String,
    isError: Boolean,
    dismissLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMs: Long = 3000L,
) {
    val clean = text.trim()
    val visible = clean.isNotEmpty() && clean != "✓"

    LaunchedEffect(clean, isError) {
        if (visible && !isError && autoDismissMs > 0L) {
            delay(autoDismissMs)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + expandVertically(tween(160)),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(150)),
        modifier = modifier,
    ) {
        val borderColor = if (isError) ArgonDanger.copy(alpha = 0.45f) else ArgonBorder
        val dotColor = if (isError) ArgonDanger else ArgonPrimary
        val textColor = if (isError) ArgonDanger else ArgonText

        Surface(
            color = ArgonPanel,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = clean,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor,
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Text(
                        text = dismissLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isError) ArgonDanger else ArgonPrimary,
                    )
                }
            }
        }
    }
}
