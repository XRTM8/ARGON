package com.argon.mobile.ui.components

import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * BiDi isolation helpers so mixed Arabic/English filenames, URLs, sizes,
 * speeds, and endpoints never visually reorder inside RTL or LTR layouts.
 */
object ArgonBidi {
    private const val LRI = "\u2066"
    private const val PDI = "\u2069"

    fun isolateLtr(value: String): String {
        if (value.isEmpty()) return value
        return "$LRI$value$PDI"
    }

    /**
     * Middle-truncates long filenames while keeping start, tail, and extension intact.
     */
    fun middleEllipsizeFilename(name: String, maxChars: Int = 30): String {
        val clean = name.trim()
        if (clean.length <= maxChars || maxChars < 12) return clean
        val dot = clean.lastIndexOf('.')
        val hasExt = dot > 0 && (clean.length - dot) <= 10
        val ext = if (hasExt) clean.substring(dot) else ""
        val stem = if (hasExt) clean.substring(0, dot) else clean
        val tailLen = ((maxChars - ext.length - 1) * 0.28).toInt().coerceIn(4, 8)
        val headLen = (maxChars - ext.length - tailLen - 1).coerceAtLeast(6)
        if (stem.length <= headLen + tailLen + 1) return clean
        return stem.take(headLen).trimEnd() + "…" + stem.takeLast(tailLen).trimStart() + ext
    }

    fun formatRelativeTime(timestampMs: Long, isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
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

    fun prettifySafTreeLabel(uri: Uri?): String? {
        uri ?: return null
        val decoded = Uri.decode(uri.lastPathSegment ?: return null)
        return decoded
            .removePrefix("primary:")
            .replace(":", " / ")
            .trim()
            .takeIf { it.isNotBlank() }
    }
}

fun View.performCrispTick() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}
