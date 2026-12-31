package com.argon.desktop

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Registers Chromium & Firefox native messaging manifests matching
 * `com.otium.downloader` so the existing browser extension can wake
 * `desktopApp` on demand.
 */
object NativeMessagingHost {

    const val HOST_NAME = "com.otium.downloader"
    const val DEFAULT_CHROMIUM_EXTENSION_ID = "ikdgdlmiillcilhcjcbmplacomoiemhk"
    const val FIREFOX_EXTENSION_ID = "argon@xrtm8.github.io"

    private val prettyJson = Json { prettyPrint = true }

    private val chromiumRegistrySubkeys = listOf(
        """HKCU\Software\Google\Chrome\NativeMessagingHosts\$HOST_NAME""",
        """HKCU\Software\Microsoft\Edge\NativeMessagingHosts\$HOST_NAME""",
        """HKCU\Software\Chromium\NativeMessagingHosts\$HOST_NAME""",
        """HKCU\Software\BraveSoftware\Brave-Browser\NativeMessagingHosts\$HOST_NAME""",
        """HKCU\Software\Vivaldi\NativeMessagingHosts\$HOST_NAME"""
    )

    private const val FIREFOX_REGISTRY_SUBKEY =
        """HKCU\Software\Mozilla\NativeMessagingHosts\$HOST_NAME"""

    fun isValidChromiumExtensionId(id: String): Boolean {
        return id.length == 32 && id.all { it in 'a'..'p' }
    }

    fun loadCustomExtensionIds(appDataDir: Path = DesktopPlatformAdapter.appDataDir()): List<String> {
        val file = appDataDir.resolve("downloader-v2").resolve("extension-ids.txt")
        if (!Files.exists(file)) return emptyList()
        return runCatching {
            Files.readAllLines(file, StandardCharsets.UTF_8)
                .map { it.trim().lowercase() }
                .filter { isValidChromiumExtensionId(it) }
                .distinct()
        }.getOrDefault(emptyList())
    }

    fun saveCustomExtensionId(
        id: String,
        appDataDir: Path = DesktopPlatformAdapter.appDataDir(),
        executablePath: Path = DesktopPlatformAdapter.currentExecutablePath()
    ): Result<List<String>> {
        val clean = id.trim().lowercase()
        if (!isValidChromiumExtensionId(clean)) {
            return Result.failure(
                IllegalArgumentException("Invalid Chromium extension ID (expected 32 characters a-p).")
            )
        }
        val stateDir = appDataDir.resolve("downloader-v2")
        Files.createDirectories(stateDir)
        val existing = loadCustomExtensionIds(appDataDir).toMutableList()
        if (clean !in existing) {
            existing.add(clean)
        }
        DesktopPlatformAdapter.writeFileAtomic(
            stateDir.resolve("extension-ids.txt"),
            existing.joinToString("\n").toByteArray(StandardCharsets.UTF_8)
        )
        val registered = register(appDataDir, executablePath)
        return Result.success(registered)
    }

    fun register(
        appDataDir: Path = DesktopPlatformAdapter.appDataDir(),
        executablePath: Path = DesktopPlatformAdapter.currentExecutablePath()
    ): List<String> {
        val registered = mutableListOf<String>()
        Files.createDirectories(appDataDir)

        val allowedOrigins = buildList {
            add("chrome-extension://$DEFAULT_CHROMIUM_EXTENSION_ID/")
            for (extId in loadCustomExtensionIds(appDataDir)) {
                val origin = "chrome-extension://$extId/"
                if (origin !in this) add(origin)
            }
        }

        val chromiumManifest = buildJsonObject {
            put("name", HOST_NAME)
            put("description", "ARGON Native Messaging Host")
            put("path", executablePath.toString())
            put("type", "stdio")
            put(
                "allowed_origins",
                buildJsonArray { allowedOrigins.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
            )
        }

        val firefoxManifest = buildJsonObject {
            put("name", HOST_NAME)
            put("description", "ARGON Native Messaging Host")
            put("path", executablePath.toString())
            put("type", "stdio")
            put(
                "allowed_extensions",
                buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(FIREFOX_EXTENSION_ID)) }
            )
        }

        val chromiumManifestPath = appDataDir.resolve("$HOST_NAME.json")
        val firefoxManifestPath = appDataDir.resolve("$HOST_NAME.firefox.json")

        runCatching {
            DesktopPlatformAdapter.writeFileAtomic(
                chromiumManifestPath,
                prettyJson.encodeToString(chromiumManifest).toByteArray(StandardCharsets.UTF_8)
            )
            DesktopPlatformAdapter.writeFileAtomic(
                firefoxManifestPath,
                prettyJson.encodeToString(firefoxManifest).toByteArray(StandardCharsets.UTF_8)
            )
        }.onFailure {
            return registered
        }

        if (DesktopPlatformAdapter.isWindows()) {
            for (subkey in chromiumRegistrySubkeys) {
                if (setWindowsRegistryDefaultValue(subkey, chromiumManifestPath.toString())) {
                    registered.add(subkey)
                }
            }
            if (setWindowsRegistryDefaultValue(FIREFOX_REGISTRY_SUBKEY, firefoxManifestPath.toString())) {
                registered.add(FIREFOX_REGISTRY_SUBKEY)
            }
        }
        return registered
    }

    private fun setWindowsRegistryDefaultValue(key: String, value: String): Boolean {
        return runCatching {
            val process = ProcessBuilder(
                "reg", "add", key, "/ve", "/t", "REG_SZ", "/d", value, "/f"
            )
                .redirectErrorStream(true)
                .start()
            process.waitFor() == 0
        }.getOrDefault(false)
    }
}
