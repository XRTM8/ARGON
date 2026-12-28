package com.argon.mobile.ui.screens

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.argon.mobile.MediaFormatItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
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

internal fun localizedCategory(category: String, strings: UiStrings): String = when (category.lowercase()) {
    "programs" -> strings.catPrograms
    "archives" -> strings.catArchives
    "media" -> strings.catMedia
    "documents" -> strings.catDocuments
    "torrents" -> strings.catTorrents
    else -> strings.catOther
}

internal val sharedThumbnailCache = object : LruCache<String, ImageBitmap>(24) {}

@Composable
internal fun rememberMediaThumbnail(thumbnailUrl: String?): State<ImageBitmap?> {
    return produceState<ImageBitmap?>(
        initialValue = thumbnailUrl?.let { sharedThumbnailCache.get(it) },
        key1 = thumbnailUrl
    ) {
        val url = thumbnailUrl ?: return@produceState
        sharedThumbnailCache.get(url)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val lower = url.trim().lowercase(Locale.US)
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@withContext null
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/133.0.0.0 Mobile Safari/537.36")
                }
                val bytes = try {
                    conn.inputStream.use { input ->
                        val maxBytes = 5 * 1024 * 1024
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) return@withContext null
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    }
                } finally {
                    conn.disconnect()
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 480) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also { bmp ->
                    sharedThumbnailCache.put(url, bmp)
                }
            }.getOrNull()
        }
    }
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
