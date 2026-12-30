package com.argon.mobile

import com.argon.mobile.storage.MediaStoreExporter
import com.argon.mobile.ui.components.ArgonBidi
import com.argon.mobile.ui.components.ErrorDiagnostics
import com.argon.mobile.ui.components.ErrorRecovery
import com.argon.mobile.ui.components.QrHelpers
import com.argon.mobile.ui.screens.extractBatchUrls
import com.argon.mobile.ui.screens.findHdMuxPair
import com.argon.mobile.ui.screens.formatBytes
import com.argon.mobile.ui.screens.formatEta
import com.argon.mobile.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgonCoreTests {

    @Test
    fun semverComparisonWorks() {
        assertTrue(UpdateChecker.compareSemver("3.2.0", "3.1.5") > 0)
        assertTrue(UpdateChecker.compareSemver("3.1.5", "3.2.0") < 0)
        assertEquals(0, UpdateChecker.compareSemver("v3.2.0", "3.2.0"))
    }

    @Test
    fun updaterSelectsArm64AndRespectsIgnoredVersion() {
        val json = """
            {
              "version": "3.2.0",
              "notes": "Release 3.2.0",
              "assets": [
                {
                  "name": "ARGON_3.2.0_arm64.apk",
                  "kind": "android-apk",
                  "arch": "arm64",
                  "url": "https://example.com/arm64.apk",
                  "size": 1000,
                  "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                },
                {
                  "name": "ARGON_3.2.0_universal.apk",
                  "kind": "android-apk",
                  "arch": "universal",
                  "url": "https://example.com/univ.apk",
                  "size": 2000
                }
              ]
            }
        """.trimIndent()

        val arm64Update = UpdateChecker.parseFeed(json, "3.1.5", null, false, listOf("arm64-v8a"))
        assertNotNull(arm64Update)
        assertEquals("ARGON_3.2.0_arm64.apk", arm64Update?.apkName)

        val ignored = UpdateChecker.parseFeed(json, "3.1.5", "3.2.0", false, listOf("arm64-v8a"))
        assertNull(ignored)

        val forced = UpdateChecker.parseFeed(json, "3.1.5", "3.2.0", true, listOf("arm64-v8a"))
        assertNotNull(forced)

        val upToDate = UpdateChecker.parseFeed(json, "3.2.0", null, true, listOf("arm64-v8a"))
        assertNull(upToDate)
    }

    @Test
    fun qrEndpointParsingWorks() {
        assertEquals("192.168.1.10:54127", QrHelpers.parseQrEndpoint("argon-flow://192.168.1.10:54127"))
        assertEquals("192.168.1.10:54127", QrHelpers.parseQrEndpoint("192.168.1.10:54127"))
        assertNull(QrHelpers.parseQrEndpoint("invalid"))
    }

    @Test
    fun formatBytesFormatsReadableUnits() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("1.0 KB", formatBytes(1024))
    }

    @Test
    fun formatEtaFormatsHoursMinutesSeconds() {
        assertEquals("45s", formatEta(45))
        assertEquals("2:05", formatEta(125))
        assertEquals("1:01:05", formatEta(3665))
    }

    @Test
    fun batchUrlExtractionDeduplicatesAndFiltersValidLinks() {
        val raw = """
            https://example.com/a.zip
            not a url
            http://example.com/b.iso
            https://example.com/a.zip
            magnet:?xt=urn:btih:123456
        """.trimIndent()
        val urls = extractBatchUrls(raw)
        assertEquals(3, urls.size)
        assertEquals("https://example.com/a.zip", urls[0])
        assertEquals("http://example.com/b.iso", urls[1])
        assertEquals("magnet:?xt=urn:btih:123456", urls[2])
    }

    @Test
    fun hdMuxPairSelectsHighestMp4VideoOnlyWithBestM4aAudio() {
        val probe = MediaProbeResult(
            url = "https://youtube.com/watch?v=1",
            platform = "youtube",
            title = "HD Test",
            uploader = null,
            thumbnail = null,
            duration = 60.0,
            formats = listOf(
                MediaFormatItem("yt-18", "mp4", "360p", 30, 5_000_000, "avc1", "mp4a", true, true, "360p"),
                MediaFormatItem("yt-137", "mp4", "1080p", 30, 25_000_000, "avc1", "none", true, false, "1080p"),
                MediaFormatItem("yt-140", "m4a", "Audio", null, 2_000_000, "none", "mp4a", false, true, "Audio")
            )
        )
        val autoPair = findHdMuxPair(probe, null)
        assertNotNull(autoPair)
        assertEquals("yt-137", autoPair?.first?.id)
        assertEquals("yt-140", autoPair?.second?.id)

        val muxedSelected = findHdMuxPair(probe, "yt-18")
        assertNull(muxedSelected)

        val explicitHdSelected = findHdMuxPair(probe, "yt-137")
        assertNotNull(explicitHdSelected)
        assertEquals("yt-137", explicitHdSelected?.first?.id)
    }

    @Test
    fun edgeCasesForFormattingAndQrWork() {
        assertEquals("0 B", formatBytes(-10))
        assertEquals("1.0 GB", formatBytes(1024L * 1024L * 1024L))
        assertEquals("0s", formatEta(0))
        assertEquals("0s", formatEta(-5))
        assertTrue(extractBatchUrls("   \n  \n ").isEmpty())
        assertNull(QrHelpers.parseQrEndpoint("   "))
        assertEquals("10.0.0.5:54127", QrHelpers.parseQrEndpoint("  argon-flow://10.0.0.5:54127  "))
    }

    @Test
    fun updaterRejectsNonHttpsApkUrlAndSanitizesPath() {
        val tmpDir = kotlin.io.path.createTempDirectory("argon-upd-test").toFile()
        try {
            val nonHttps = runCatching {
                UpdateChecker.resolveSafeApkDestination("http://insecure.example.com/app.apk", "app.apk", tmpDir)
            }
            assertTrue(nonHttps.isFailure)

            val resolved = UpdateChecker.resolveSafeApkDestination(
                "https://github.com/XRTM8/ARGON/releases/download/v3.2.8/app.apk",
                "../../evil/ARGON_3.2.8.apk",
                tmpDir
            )
            assertEquals("ARGON_3.2.8.apk", resolved.name)
            assertEquals(tmpDir.canonicalPath, resolved.parentFile?.canonicalPath)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun updaterHandlesMalformedJsonAndMissingApkGracefully() {
        assertNull(UpdateChecker.parseFeed("{not valid json", "3.3.3", null, false, listOf("arm64-v8a")))
        assertNull(UpdateChecker.parseFeed("""{"version":"3.4.0","assets":[]}""", "3.3.3", null, false, listOf("arm64-v8a")))
    }

    @Test
    fun updaterPrefersExactArchOverUniversalAndRejectsDowngrade() {
        val json = """
            {
              "version": "3.1.0",
              "assets": [
                { "name": "ARGON_3.1.0_universal.apk", "kind": "android-apk", "arch": "universal", "url": "https://example.com/u.apk", "size": 100 },
                { "name": "ARGON_3.1.0_arm64.apk", "kind": "android-apk", "arch": "arm64", "url": "https://example.com/a.apk", "size": 100 }
              ]
            }
        """.trimIndent()
        assertNull(UpdateChecker.parseFeed(json, "3.3.3", null, true, listOf("arm64-v8a")))
    }

    @Test
    fun sanitizeFilenameStripsTraversalAndIllegalChars() {
        assertEquals("secret.txt", MediaStoreExporter.sanitizeFilename("../../secret.txt"))
        assertEquals("secret.txt", MediaStoreExporter.sanitizeFilename("..\\..\\secret.txt"))
        assertEquals("my_file_name.mp4", MediaStoreExporter.sanitizeFilename("my:file*name.mp4"))
        assertEquals("download", MediaStoreExporter.sanitizeFilename("..."))
        assertEquals("download", MediaStoreExporter.sanitizeFilename("   "))
    }

    @Test
    fun bidiIsolationAndRelativeTimeWork() {
        assertEquals("", ArgonBidi.isolateLtr(""))
        assertEquals("\u206612.4 MB/s\u2069", ArgonBidi.isolateLtr("12.4 MB/s"))
        assertEquals("just now", ArgonBidi.formatRelativeTime(100_000L, isArabic = false, nowMs = 130_000L))
        assertEquals("الآن", ArgonBidi.formatRelativeTime(100_000L, isArabic = true, nowMs = 130_000L))
        assertEquals("5m ago", ArgonBidi.formatRelativeTime(0L + 1000L, isArabic = false, nowMs = 301_000L))
        assertEquals("منذ 2 س", ArgonBidi.formatRelativeTime(1000L, isArabic = true, nowMs = 7_201_000L))
    }

    @Test
    fun errorDiagnosticsClassifiesCommonFailures() {
        val expired = ErrorDiagnostics.diagnose("HTTP 403 Forbidden (URL expired)", isArabic = false)
        assertEquals("auth_expired", expired?.code)
        assertEquals(ErrorRecovery.REFRESH_URL, expired?.recovery)

        val disk = ErrorDiagnostics.diagnose("write failed: ENOSPC no space left on device", isArabic = false)
        assertEquals("storage_full", disk?.code)
        assertEquals(ErrorRecovery.STORAGE, disk?.recovery)

        val net = ErrorDiagnostics.diagnose("java.net.UnknownHostException: host", isArabic = true)
        assertEquals("network", net?.code)
        assertEquals(ErrorRecovery.RETRY, net?.recovery)

        val rate = ErrorDiagnostics.diagnose("HTTP 429 Too Many Requests", isArabic = false)
        assertEquals("rate_limited", rate?.code)
        assertEquals(ErrorRecovery.RETRY, rate?.recovery)

        assertNull(ErrorDiagnostics.diagnose("   ", isArabic = false))
    }
}
