package com.argon.mobile

import com.argon.mobile.ui.components.QrHelpers
import com.argon.mobile.ui.screens.formatBytes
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
}
