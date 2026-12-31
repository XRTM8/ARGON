package com.argon.core

import com.argon.core.bridge.FakeArgonEngineBridge
import com.argon.core.bridge.FakeBridgePreset
import com.argon.core.diagnostics.ErrorDiagnostics
import com.argon.core.diagnostics.ErrorRecovery
import com.argon.core.diagnostics.PeerDeviceKind
import com.argon.core.format.formatBytes
import com.argon.core.format.formatEta
import com.argon.core.format.formatPercent
import com.argon.core.format.formatSpeed
import com.argon.core.format.inferCategoryFromFilename
import com.argon.core.format.middleEllipsizeFilename
import com.argon.core.i18n.argonStrings
import com.argon.core.model.AppLanguage
import com.argon.core.model.DownloadFilter
import com.argon.core.model.DownloadStatus
import com.argon.core.model.HistoryEntry
import com.argon.core.model.MainTab
import com.argon.core.model.MediaCategory
import com.argon.core.state.ArgonAppStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedCoreTest {

    @Test
    fun formattersProduceExpectedValues() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1 KB", formatBytes(1024L))
        assertEquals("1.5 MB", formatBytes(1536L * 1024L))

        assertEquals("0 B/s", formatSpeed(0.0))
        assertEquals("2.5 MB/s", formatSpeed(2.5 * 1024.0 * 1024.0))

        assertEquals("--", formatEta(0L))
        assertEquals("45s", formatEta(45L, isArabic = false))
        assertEquals("45ث", formatEta(45L, isArabic = true))
        assertEquals("2m 5s", formatEta(125L, isArabic = false))

        assertEquals(50, formatPercent(500L, 1000L))
        assertEquals(0, formatPercent(500L, 0L))
        assertEquals(100, formatPercent(1500L, 1000L))

        val truncated = middleEllipsizeFilename(
            "very-long-release-archive-name-for-argon-v4.tar.gz",
            maxLength = 28,
        )
        assertTrue(truncated.contains("…"))
        assertTrue(truncated.endsWith(".gz"))
        assertTrue(truncated.length <= 28)

        assertEquals(MediaCategory.VIDEO, inferCategoryFromFilename("clip.mp4"))
        assertEquals(MediaCategory.ARCHIVE, inferCategoryFromFilename("bundle.zip"))
        assertEquals(MediaCategory.SOFTWARE, inferCategoryFromFilename("setup.exe"))
    }

    @Test
    fun errorDiagnosticsCoversHttpStorageAndFlowErrors() {
        assertNull(ErrorDiagnostics.diagnose("   ", isArabic = false))

        val expired = ErrorDiagnostics.diagnose("HTTP 403 Forbidden: expired", isArabic = true)
        assertNotNull(expired)
        assertEquals("auth_expired", expired.code)
        assertEquals(ErrorRecovery.REFRESH_URL, expired.recovery)

        val storage = ErrorDiagnostics.diagnose("ENOSPC: no space left on device", isArabic = false)
        assertNotNull(storage)
        assertEquals("storage_full", storage.code)
        assertEquals(ErrorRecovery.STORAGE, storage.recovery)

        val flowRejected = ErrorDiagnostics.diagnoseFlowError("Transfer rejected by peer", isArabic = true)
        assertNotNull(flowRejected)
        assertEquals("flow_rejected", flowRejected.code)

        val flowOffline = ErrorDiagnostics.diagnoseFlowError("Connection refused: peer offline", isArabic = false)
        assertNotNull(flowOffline)
        assertEquals("flow_offline", flowOffline.code)
        assertEquals(ErrorRecovery.FLOW_NETWORK, flowOffline.recovery)

        assertEquals(PeerDeviceKind.PHONE, ErrorDiagnostics.inferPeerDeviceKind("Pixel 9 Pro"))
        assertEquals(PeerDeviceKind.DESKTOP, ErrorDiagnostics.inferPeerDeviceKind("MacBook Studio"))
        assertEquals(PeerDeviceKind.GENERIC, ErrorDiagnostics.inferPeerDeviceKind("Unknown Device"))
    }

    @Test
    fun stringsAvoidLegacyBranding() {
        for (lang in AppLanguage.entries) {
            val s = argonStrings(lang)
            assertEquals("ARGON", s.brandWordmark)
            assertTrue(!s.browserSubtitle.contains("آرغون"))
        }
    }

    @Test
    fun downloadsAndFlowStoresOperateCleanly() = runTest {
        val bridge = FakeArgonEngineBridge(FakeBridgePreset.ACTIVE_SHOWCASE)
        val store = ArgonAppStore(bridge)

        assertEquals(MainTab.DOWNLOADS, store.activeTab.value)
        assertEquals(3, store.downloads.snapshot.value.tasks.size)

        // Add & filter
        val addedId = store.downloads.addDownload("https://example.com/archive.zip").getOrThrow()
        assertEquals(4, store.downloads.snapshot.value.tasks.size)
        store.downloads.setFilter(DownloadFilter.ERROR)
        assertEquals(1, store.downloads.filteredTasks().size)
        store.downloads.setFilter(DownloadFilter.ALL)

        // Pause & resume
        store.downloads.pause(addedId)
        val paused = store.downloads.snapshot.value.tasks.first { it.id == addedId }
        assertEquals(DownloadStatus.PAUSED, paused.status)
        store.downloads.resume(addedId)
        val resumed = store.downloads.snapshot.value.tasks.first { it.id == addedId }
        assertEquals(DownloadStatus.DOWNLOADING, resumed.status)

        // Clear completed
        val removed = store.downloads.clearCompleted().getOrThrow()
        assertEquals(1, removed)

        // Flow transfer selection, removal, and clear finished
        assertEquals(3, store.flow.visibleTransfers().size)
        store.flow.clearFinishedTransfers()
        // Only the 1 active transfer should remain visible
        assertEquals(1, store.flow.visibleTransfers().size)
        store.flow.selectAllVisible()
        store.flow.removeSelectedTransfers()
        assertTrue(store.flow.visibleTransfers().isEmpty())

        // History store
        store.history.addEntry(
            HistoryEntry(
                id = "h-1",
                taskId = "task-3",
                filename = "keynote-2026-4k-master.mp4",
                url = "https://example.com/keynote-2026-4k-master.mp4",
                category = MediaCategory.VIDEO,
                totalBytes = 1_850_000_000L,
            ),
        )
        store.history.setCategoryFilter(MediaCategory.ARCHIVE)
        assertTrue(store.history.filteredEntries().isEmpty())
        store.history.setCategoryFilter(MediaCategory.VIDEO)
        assertEquals(1, store.history.filteredEntries().size)

        // Notice ignores blank messages
        store.postNotice("   ")
        assertNull(store.statusNotice.value)
        store.postNotice("Ready")
        assertNotNull(store.statusNotice.value)
    }
}
