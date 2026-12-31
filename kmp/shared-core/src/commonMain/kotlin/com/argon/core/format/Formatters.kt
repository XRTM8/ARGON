package com.argon.core.format

import com.argon.core.model.MediaCategory
import kotlin.math.roundToLong

private val BYTE_UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < BYTE_UNITS.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (unitIndex == 0) {
        "${bytes} B"
    } else {
        "${formatOneDecimal(value)} ${BYTE_UNITS[unitIndex]}"
    }
}

fun formatSpeed(bytesPerSec: Double): String {
    if (!bytesPerSec.isFinite() || bytesPerSec <= 0.0) return "0 B/s"
    var value = bytesPerSec
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < BYTE_UNITS.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (unitIndex == 0) {
        "${value.roundToLong()} B/s"
    } else {
        "${formatOneDecimal(value)} ${BYTE_UNITS[unitIndex]}/s"
    }
}

fun formatSpeed(bytesPerSec: Long): String = formatSpeed(bytesPerSec.toDouble())

fun formatEta(seconds: Long, isArabic: Boolean = false): String {
    if (seconds <= 0L) return "--"
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val secs = seconds % 60L
    return when {
        hours > 0L -> if (isArabic) "${hours}س ${minutes}د" else "${hours}h ${minutes}m"
        minutes > 0L -> if (isArabic) "${minutes}د ${secs}ث" else "${minutes}m ${secs}s"
        else -> if (isArabic) "${secs}ث" else "${secs}s"
    }
}

fun formatPercent(downloadedBytes: Long, totalBytes: Long): Int {
    if (totalBytes <= 0L) return 0
    return ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100.0)
        .roundToLong()
        .coerceIn(0L, 100L)
        .toInt()
}

fun middleEllipsizeFilename(filename: String, maxLength: Int = 36): String {
    val clean = filename.trim()
    if (clean.length <= maxLength || maxLength < 10) return clean

    val dotIndex = clean.lastIndexOf('.')
    val hasExtension = dotIndex > 0 && dotIndex < clean.lastIndex && (clean.length - dotIndex) <= 12
    val ellipsis = "…"

    return if (hasExtension) {
        val ext = clean.substring(dotIndex)
        val stem = clean.substring(0, dotIndex)
        val available = (maxLength - ext.length - ellipsis.length).coerceAtLeast(4)
        val headLen = (available * 6) / 10
        val tailLen = (available - headLen).coerceAtLeast(1)
        if (stem.length <= headLen + tailLen) {
            clean
        } else {
            stem.take(headLen) + ellipsis + stem.takeLast(tailLen) + ext
        }
    } else {
        val available = (maxLength - ellipsis.length).coerceAtLeast(4)
        val headLen = (available * 6) / 10
        val tailLen = (available - headLen).coerceAtLeast(1)
        clean.take(headLen) + ellipsis + clean.takeLast(tailLen)
    }
}

fun inferCategoryFromFilename(filename: String): MediaCategory {
    val ext = filename.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "m4v" -> MediaCategory.VIDEO
        "mp3", "flac", "wav", "aac", "ogg", "opus", "m4a" -> MediaCategory.AUDIO
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst" -> MediaCategory.ARCHIVE
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "epub" -> MediaCategory.DOCUMENT
        "exe", "msi", "apk", "dmg", "pkg", "deb", "rpm", "appimage", "iso" -> MediaCategory.SOFTWARE
        "jpg", "jpeg", "png", "webp", "gif", "svg", "bmp", "heic", "avif" -> MediaCategory.IMAGE
        else -> MediaCategory.OTHER
    }
}

private fun formatOneDecimal(value: Double): String {
    val roundedTenths = (value * 10.0).roundToLong()
    val whole = roundedTenths / 10L
    val frac = kotlin.math.abs(roundedTenths % 10L)
    return if (frac == 0L) "$whole" else "$whole.$frac"
}
