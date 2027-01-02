package com.argon.desktop

import com.argon.core.model.AppSettings
import com.argon.core.model.HistoryEntry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Atomic JSON persistence for KMP Desktop settings & download history under `%APPDATA%/ARGON/kmp-state/`.
 */
object DesktopStatePersistence {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private fun stateDir(baseDir: Path = DesktopPlatformAdapter.appDataDir()): Path =
        baseDir.resolve("kmp-state")

    fun loadSettings(baseDir: Path = DesktopPlatformAdapter.appDataDir()): AppSettings {
        val file = stateDir(baseDir).resolve("settings.json")
        if (!Files.exists(file)) return AppSettings()
        return runCatching {
            val raw = Files.readString(file, StandardCharsets.UTF_8)
            json.decodeFromString<AppSettings>(raw)
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings, baseDir: Path = DesktopPlatformAdapter.appDataDir()) {
        runCatching {
            val file = stateDir(baseDir).resolve("settings.json")
            DesktopPlatformAdapter.writeFileAtomic(
                file,
                json.encodeToString(settings).toByteArray(StandardCharsets.UTF_8),
            )
        }
    }

    fun loadHistory(baseDir: Path = DesktopPlatformAdapter.appDataDir()): List<HistoryEntry> {
        val file = stateDir(baseDir).resolve("history.json")
        if (!Files.exists(file)) return emptyList()
        return runCatching {
            val raw = Files.readString(file, StandardCharsets.UTF_8)
            json.decodeFromString<List<HistoryEntry>>(raw)
        }.getOrDefault(emptyList())
    }

    fun saveHistory(entries: List<HistoryEntry>, baseDir: Path = DesktopPlatformAdapter.appDataDir()) {
        runCatching {
            val file = stateDir(baseDir).resolve("history.json")
            DesktopPlatformAdapter.writeFileAtomic(
                file,
                json.encodeToString(entries.take(500)).toByteArray(StandardCharsets.UTF_8),
            )
        }
    }
}
