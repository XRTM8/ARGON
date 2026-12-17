package com.argon.mobile.ui.screens

import com.argon.mobile.MediaFormatItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import java.util.Locale

internal fun extractBatchUrls(raw: String): List<String> {
    return raw.lines()
        .map { it.trim() }
        .filter { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("magnet:?") }
        .distinct()
}

internal fun findHdMuxPair(
    probe: MediaProbeResult,
    selectedFormatId: String?,
): Pair<MediaFormatItem, MediaFormatItem>? {
    val bestAudio = probe.formats
        .filter { !it.hasVideo && it.hasAudio && (it.ext.equals("m4a", true) || it.ext.equals("mp4", true)) }
        .maxByOrNull { it.filesize ?: 0L }
        ?: return null

    if (selectedFormatId != null) {
        val chosen = probe.formats.find { it.id == selectedFormatId } ?: return null
        if (chosen.hasVideo && !chosen.hasAudio && chosen.ext.equals("mp4", true)) {
            return chosen to bestAudio
        }
        return null
    }

    val bestMuxedHeight = probe.formats
        .filter { it.hasVideo && it.hasAudio }
        .maxOfOrNull { parseResolutionHeight(it.resolution) } ?: 0
    val bestHdVideoOnly = probe.formats
        .filter { it.hasVideo && !it.hasAudio && it.ext.equals("mp4", true) }
        .maxByOrNull { parseResolutionHeight(it.resolution) * 1000L + ((it.filesize ?: 0L) / 1024L) }
        ?: return null

    return if (parseResolutionHeight(bestHdVideoOnly.resolution) > bestMuxedHeight) {
        bestHdVideoOnly to bestAudio
    } else null
}

private fun parseResolutionHeight(res: String): Int {
    val m = Regex("""(\d{3,4})p?""").find(res) ?: return 0
    return m.groupValues[1].toIntOrNull() ?: 0
}

internal fun localizedStatus(status: String, strings: UiStrings): String = when (status.lowercase()) {
    "queued" -> strings.statusQueued
    "downloading" -> strings.statusDownloading
    "paused" -> strings.statusPaused
    "completed" -> strings.statusCompleted
    "error" -> strings.statusError
    else -> status
}

fun formatEta(seconds: Long): String {
    if (seconds <= 0) return "0s"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        m > 0 -> String.format(Locale.US, "%d:%02d", m, s)
        else -> "${s}s"
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return String.format(Locale.US, "%.1f %s", value, units[idx])
}
