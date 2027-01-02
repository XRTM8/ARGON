package com.argon.desktop

import com.argon.core.model.AppLanguage
import com.argon.core.model.AppSettings
import com.argon.core.model.AppThemeMode
import com.argon.core.model.DownloadStatus
import com.argon.core.model.HistoryEntry
import com.argon.core.model.MediaCategory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopStatePersistenceAndUpdateTest {

    @Test
    fun persistsAndReloadsSettingsAndHistory() {
        val tempDir = Files.createTempDirectory("argon-kmp-state-test")
        try {
            val settings = AppSettings(
                language = AppLanguage.EN,
                themeMode = AppThemeMode.LIGHT,
                speedLimitBytesPerSec = 5L * 1024L * 1024L,
                downloadDirectory = "D:/Downloads",
            )
            DesktopStatePersistence.saveSettings(settings, tempDir)
            val loadedSettings = DesktopStatePersistence.loadSettings(tempDir)
            assertEquals(settings.language, loadedSettings.language)
            assertEquals(settings.themeMode, loadedSettings.themeMode)
            assertEquals(settings.speedLimitBytesPerSec, loadedSettings.speedLimitBytesPerSec)
            assertEquals(settings.downloadDirectory, loadedSettings.downloadDirectory)

            val history = listOf(
                HistoryEntry(
                    id = "h1",
                    taskId = "t1",
                    filename = "file.zip",
                    url = "https://example.com/file.zip",
                    category = MediaCategory.ARCHIVE,
                    totalBytes = 4096L,
                    completedAtEpochMs = 123456L,
                    status = DownloadStatus.COMPLETED,
                    savePath = "D:/Downloads/file.zip",
                )
            )
            DesktopStatePersistence.saveHistory(history, tempDir)
            val loadedHistory = DesktopStatePersistence.loadHistory(tempDir)
            assertEquals(1, loadedHistory.size)
            assertEquals("file.zip", loadedHistory.first().filename)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun comparesSemverProperly() {
        assertTrue(DesktopUpdateChecker.compareSemver("4.0.1", "4.0.0") > 0)
        assertTrue(DesktopUpdateChecker.compareSemver("4.1.0", "4.0.9") > 0)
        assertEquals(0, DesktopUpdateChecker.compareSemver("4.0.0", "4.0.0"))
        assertTrue(DesktopUpdateChecker.compareSemver("3.5.0", "4.0.0") < 0)
    }
}
