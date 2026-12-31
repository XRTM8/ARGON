package com.argon.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.argon.core.format.middleEllipsizeFilename as coreMiddleEllipsize

/**
 * BiDi isolation helpers so mixed Arabic/English filenames, URLs, sizes,
 * speeds, shortcuts, and endpoints never visually reorder inside RTL or LTR UIs.
 */
object ArgonBidi {
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    fun isolateLtr(value: String): String {
        if (value.isEmpty()) return value
        return "$LRI$value$PDI"
    }

    fun middleEllipsizeFilename(name: String, maxChars: Int = 36): String =
        coreMiddleEllipsize(filename = name, maxLength = maxChars)

    fun formatRelativeTime(timestampMs: Long, nowMs: Long, isArabic: Boolean): String {
        if (timestampMs <= 0L || nowMs <= 0L) return ""
        val diffSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> if (isArabic) "الآن" else "just now"
            diffSec < 3600L -> {
                val m = diffSec / 60L
                if (isArabic) "منذ $m د" else "${m}m ago"
            }
            diffSec < 86400L -> {
                val h = diffSec / 3600L
                if (isArabic) "منذ $h س" else "${h}h ago"
            }
            else -> {
                val d = diffSec / 86400L
                if (isArabic) "منذ $d ي" else "${d}d ago"
            }
        }
    }
}

/**
 * Mandatory LTR-isolated text composable for technical values:
 * speeds (`2 MB/s`), sizes (`1.4 GB`), `IP:Port`, `Ctrl+K`, filenames, and `Flow LAN`.
 */
@Composable
fun ArgonLtrText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    softWrap: Boolean = maxLines > 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    tabularNums: Boolean = true,
) {
    val resolvedStyle = if (tabularNums) {
        style.copy(fontFeatureSettings = "tnum")
    } else {
        style
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = resolvedStyle,
            fontWeight = fontWeight,
            textAlign = textAlign,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
        )
    }
}
