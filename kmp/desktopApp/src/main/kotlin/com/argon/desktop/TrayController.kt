package com.argon.desktop

import java.awt.Color
import java.awt.Font
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Windows/Desktop system tray integration using AWT [SystemTray].
 *
 * Uses a monochrome obsidian ARGON icon generated in-memory if no external PNG
 * icon resource is supplied, with quick actions for show, pause all, resume all,
 * and quit.
 */
class TrayController(
    private val tooltip: String = "ARGON",
    private val isArabic: () -> Boolean = { true },
    private val onShow: () -> Unit,
    private val onPauseAll: () -> Unit,
    private val onResumeAll: () -> Unit,
    private val onQuit: () -> Unit
) : AutoCloseable {

    private var trayIcon: TrayIcon? = null

    fun install(iconFile: File? = null): Boolean {
        if (!SystemTray.isSupported()) return false
        if (trayIcon != null) return true

        val image = loadIconImage(iconFile) ?: createMonochromeIcon(32)
        val menu = PopupMenu().apply {
            val ar = isArabic()
            val showItem = MenuItem(if (ar) "فتح ARGON" else "Open ARGON").apply {
                addActionListener { onShow() }
            }
            val pauseItem = MenuItem(if (ar) "إيقاف الكل مؤقتاً" else "Pause All").apply {
                addActionListener { onPauseAll() }
            }
            val resumeItem = MenuItem(if (ar) "استئناف الكل" else "Resume All").apply {
                addActionListener { onResumeAll() }
            }
            val quitItem = MenuItem(if (ar) "خروج" else "Quit").apply {
                addActionListener { onQuit() }
            }
            add(showItem)
            add(pauseItem)
            add(resumeItem)
            addSeparator()
            add(quitItem)
        }

        val icon = TrayIcon(image, tooltip, menu).apply {
            isImageAutoSize = true
            addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) {
                    if (e.button == MouseEvent.BUTTON1) {
                        onShow()
                    }
                }
            })
        }

        return try {
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
            true
        } catch (_: Exception) {
            false
        }
    }

    fun showNotification(title: String, message: String, type: TrayIcon.MessageType = TrayIcon.MessageType.INFO) {
        trayIcon?.displayMessage(title, message, type)
    }

    override fun close() {
        val icon = trayIcon ?: return
        trayIcon = null
        try {
            SystemTray.getSystemTray().remove(icon)
        } catch (_: Exception) {
            // Ignore tray removal errors on shutdown
        }
    }

    private fun loadIconImage(file: File?): Image? {
        if (file == null || !file.exists()) return null
        return try {
            ImageIO.read(file)
        } catch (_: Exception) {
            null
        }
    }

    private fun createMonochromeIcon(size: Int): BufferedImage {
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

            // ZOETX monochrome obsidian badge (#0B0B0B fill, #242424 border, #F2F2F0 glyph)
            val arc = (size * 0.28f).toInt()
            g.color = Color(0x0B, 0x0B, 0x0B)
            g.fillRoundRect(1, 1, size - 2, size - 2, arc, arc)

            g.color = Color(0x24, 0x24, 0x24)
            g.drawRoundRect(1, 1, size - 3, size - 3, arc, arc)

            g.color = Color(0xF2, 0xF2, 0xF0)
            g.font = Font(Font.SANS_SERIF, Font.BOLD, (size * 0.58f).toInt())
            val metrics = g.fontMetrics
            val glyph = "A"
            val x = (size - metrics.stringWidth(glyph)) / 2
            val y = (size - metrics.height) / 2 + metrics.ascent
            g.drawString(glyph, x, y)
        } finally {
            g.dispose()
        }
        return img
    }
}
