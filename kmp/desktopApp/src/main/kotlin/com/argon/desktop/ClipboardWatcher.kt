package com.argon.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.net.URI

/**
 * Optional background clipboard watcher that detects downloadable HTTP/HTTPS URLs
 * and emits them via [onUrlDetected] without interrupting the user.
 */
class ClipboardWatcher(
    private val isEnabled: () -> Boolean,
    private val pollIntervalMs: Long = 800L,
    private val onUrlDetected: (String) -> Unit
) : AutoCloseable {

    private var job: Job? = null
    @Volatile
    private var lastSeen: String = ""

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(pollIntervalMs)
                if (!isEnabled()) continue
                val text = readClipboardText() ?: continue
                val trimmed = text.trim()
                if (trimmed.length <= 10 || trimmed.length >= 2048 || trimmed == lastSeen) continue
                lastSeen = trimmed
                if (isDownloadableUrl(trimmed)) {
                    onUrlDetected(trimmed)
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    override fun close() {
        stop()
    }

    private fun readClipboardText(): String? {
        return try {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            if (!clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) return null
            clipboard.getData(DataFlavor.stringFlavor) as? String
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val DOWNLOAD_EXTENSIONS = setOf(
            ".zip", ".rar", ".7z", ".tar", ".gz",
            ".exe", ".msi", ".iso", ".dmg", ".apk",
            ".mp4", ".mkv", ".mp3", ".pdf", ".epub"
        )

        private val MEDIA_HOSTS = setOf(
            "youtube.com", "www.youtube.com", "youtu.be", "m.youtube.com",
            "vimeo.com", "twitter.com", "x.com", "tiktok.com", "www.tiktok.com",
            "instagram.com", "www.instagram.com", "reddit.com", "www.reddit.com",
            "soundcloud.com", "twitch.tv", "www.twitch.tv", "dailymotion.com"
        )

        fun isDownloadableUrl(raw: String): Boolean {
            val uri = try {
                URI(raw.trim())
            } catch (_: Exception) {
                return false
            }
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host?.lowercase() ?: return false
            val path = uri.path?.lowercase() ?: ""
            if (DOWNLOAD_EXTENSIONS.any { path.endsWith(it) }) return true
            if (host in MEDIA_HOSTS) return true
            return false
        }
    }
}
