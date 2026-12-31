package com.argon.desktop

import java.awt.Desktop
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * Desktop OS integration helpers (Windows-first) mirroring the security
 * boundaries in `src-tauri/src/lib.rs` and `src-tauri/src/tray.rs`.
 */
object DesktopPlatformAdapter {

    private const val AUTOSTART_REG_KEY = """HKCU\Software\Microsoft\Windows\CurrentVersion\Run"""
    private val secureRandom = SecureRandom()

    fun isWindows(): Boolean {
        return System.getProperty("os.name", "")
            .lowercase(Locale.ROOT)
            .contains("win")
    }

    fun appDataDir(): Path {
        val base = if (isWindows()) {
            System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                ?: System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
                ?: System.getProperty("user.home")
        } else {
            System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
                ?: Paths.get(System.getProperty("user.home"), ".config").toString()
        }
        return Paths.get(base, "ARGON")
    }

    fun defaultDownloadsDir(): Path {
        val home = System.getProperty("user.home")
        return Paths.get(home, "Downloads")
    }

    fun currentExecutablePath(): Path {
        val javaCmd = ProcessHandle.current().info().command().orElse(null)
        if (!javaCmd.isNullOrBlank()) {
            return Paths.get(javaCmd).toAbsolutePath()
        }
        return Paths.get(System.getProperty("user.dir"), "ARGON.exe").toAbsolutePath()
    }

    fun writeFileAtomic(target: Path, bytes: ByteArray) {
        val parent = target.parent
        if (parent != null) Files.createDirectories(parent)
        val tmp = target.resolveSibling("${target.fileName}.tmp")
        Files.write(tmp, bytes)
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING)
            } catch (e: Exception) {
                runCatching { Files.deleteIfExists(tmp) }
                throw e
            }
        }
    }

    fun loadOrCreateBridgeToken(dir: Path = appDataDir()): String {
        val tokenFile = dir.resolve("downloader-v2").resolve("bridge-token.txt")
        if (Files.exists(tokenFile)) {
            val existing = runCatching {
                Files.readString(tokenFile, StandardCharsets.UTF_8).trim()
            }.getOrDefault("")
            if (existing.length >= 24) return existing
        }
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        val token = "br" + bytes.joinToString("") { "%02x".format(it) }
        runCatching { writeFileAtomic(tokenFile, token.toByteArray(StandardCharsets.UTF_8)) }
        return token
    }

    fun allowedDownloadRoots(extraRoots: Collection<String> = emptyList()): List<Path> {
        val candidates = buildList {
            add(defaultDownloadsDir())
            add(appDataDir())
            extraRoots.forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty()) add(Paths.get(trimmed))
            }
        }
        return candidates
            .mapNotNull { path -> runCatching { path.toRealPath() }.getOrNull() }
            .distinct()
    }

    fun isForbiddenSystemPath(path: Path): Boolean {
        val normalized = path.toAbsolutePath().normalize().toString().lowercase(Locale.ROOT)
        return if (isWindows()) {
            normalized.startsWith("""c:\windows""") ||
                normalized.startsWith("""c:\program files""") ||
                normalized.startsWith("""c:\program files (x86)""") ||
                normalized.startsWith("""c:\programdata""")
        } else {
            normalized == "/" ||
                normalized.startsWith("/bin") ||
                normalized.startsWith("/sbin") ||
                normalized.startsWith("/usr") ||
                normalized.startsWith("/etc") ||
                normalized.startsWith("/sys") ||
                normalized.startsWith("/proc")
        }
    }

    fun resolveSafeUserFile(
        filePath: String,
        extraRoots: Collection<String> = emptyList()
    ): Result<Path> {
        val clean = filePath.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("File path is empty"))
        }
        val rawPath = Paths.get(clean)
        val resolved = if (rawPath.isAbsolute) rawPath else defaultDownloadsDir().resolve(rawPath.fileName)
        if (!Files.exists(resolved)) {
            return Result.failure(IllegalArgumentException("File does not exist on disk"))
        }
        if (Files.isSymbolicLink(resolved) || !Files.isRegularFile(resolved)) {
            return Result.failure(SecurityException("Security violation: access to this path is restricted"))
        }
        val canonical = runCatching { resolved.toRealPath() }.getOrElse {
            return Result.failure(it)
        }
        if (isForbiddenSystemPath(canonical)) {
            return Result.failure(SecurityException("Security violation: access to this path is restricted"))
        }
        val allowed = allowedDownloadRoots(extraRoots)
        if (allowed.none { canonical.startsWith(it) }) {
            return Result.failure(
                SecurityException("Security violation: target file is outside user download directories")
            )
        }
        return Result.success(canonical)
    }

    fun openFile(filePath: String, extraRoots: Collection<String> = emptyList()): Result<Unit> {
        return resolveSafeUserFile(filePath, extraRoots).mapCatching { path ->
            val file = path.toFile()
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file)
            } else if (isWindows()) {
                ProcessBuilder("cmd", "/c", "start", "", file.absolutePath).start()
            } else {
                ProcessBuilder("xdg-open", file.absolutePath).start()
            }
        }
    }

    fun revealInFolder(filePath: String, extraRoots: Collection<String> = emptyList()): Result<Unit> {
        return resolveSafeUserFile(filePath, extraRoots).mapCatching { path ->
            val file = path.toFile()
            if (isWindows()) {
                ProcessBuilder("explorer.exe", "/select,", file.absolutePath).start()
            } else if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                Desktop.getDesktop().browseFileDirectory(file)
            } else {
                val parent = file.parentFile ?: File(".")
                ProcessBuilder("xdg-open", parent.absolutePath).start()
            }
        }
    }

    fun deleteFile(filePath: String, extraRoots: Collection<String> = emptyList()): Result<Unit> {
        if (filePath.isBlank()) return Result.success(Unit)
        return resolveSafeUserFile(filePath, extraRoots).mapCatching { path ->
            Files.deleteIfExists(path)
        }
    }

    fun verifyFileSha256(filePath: String, extraRoots: Collection<String> = emptyList()): Result<String> {
        return resolveSafeUserFile(filePath, extraRoots).mapCatching { path ->
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(path.toFile()).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
    }

    fun systemShutdown(action: String = "shutdown", cancel: Boolean = false): Result<Unit> {
        if (!isWindows()) {
            return Result.failure(UnsupportedOperationException("System power actions are only implemented on Windows"))
        }
        val cmd = if (cancel) {
            listOf("shutdown", "/a")
        } else {
            when (action.lowercase(Locale.ROOT)) {
                "shutdown" -> listOf("shutdown", "/s", "/t", "60")
                "sleep" -> listOf("rundll32.exe", "powrprof.dll,SetSuspendState", "0,1,0")
                "hibernate" -> listOf("shutdown", "/h")
                "lock" -> listOf("rundll32.exe", "user32.dll,LockWorkStation")
                "none" -> return Result.success(Unit)
                else -> return Result.failure(IllegalArgumentException("Unsupported completion action: $action"))
            }
        }
        return runCatching {
            ProcessBuilder(cmd).start()
            Unit
        }
    }

    fun syncWindowsAutostart(enabled: Boolean): Result<Unit> {
        if (!isWindows()) return Result.success(Unit)
        val cmd = if (enabled) {
            val exe = currentExecutablePath().toString()
            listOf("reg", "add", AUTOSTART_REG_KEY, "/v", "ARGON", "/t", "REG_SZ", "/d", "\"$exe\" --minimized", "/f")
        } else {
            listOf("reg", "delete", AUTOSTART_REG_KEY, "/v", "ARGON", "/f")
        }
        return runCatching {
            val exit = ProcessBuilder(cmd).redirectErrorStream(true).start().waitFor()
            if (enabled && exit != 0) {
                error("Cannot update startup registry (exit $exit)")
            }
        }
    }
}
