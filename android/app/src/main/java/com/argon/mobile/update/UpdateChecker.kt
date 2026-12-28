package com.argon.mobile.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppUpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val expectedSha256: String?,
    val sizeBytes: Long,
)

object UpdateChecker {
    private const val FEED_URL =
        "https://github.com/XRTM8/ARGON/releases/latest/download/latest.json"
    private const val GITHUB_API_URL =
        "https://api.github.com/repos/XRTM8/ARGON/releases/latest"

    private fun fetchJsonWithRedirects(startUrl: String): String {
        var current = startUrl
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "ARGON-Android")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                    ?: error("Redirect without Location ($code)")
                val resolved = URL(URL(current), loc).toString()
                if (!resolved.startsWith("https://", ignoreCase = true)) {
                    conn.disconnect()
                    error("Refusing insecure redirect to non-HTTPS URL")
                }
                current = resolved
                conn.disconnect()
                return@repeat
            }
            if (code !in 200..299) {
                conn.disconnect()
                error("HTTP $code")
            }
            return try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects")
    }

    fun checkForUpdate(
        currentVersion: String,
        ignoredVersion: String?,
        force: Boolean,
    ): Result<AppUpdateInfo?> = runCatching {
        val abis = Build.SUPPORTED_ABIS.toList()
        val feedBody = runCatching { fetchJsonWithRedirects(FEED_URL) }.getOrNull()
        if (feedBody != null) {
            val parsed = runCatching {
                parseFeed(feedBody, currentVersion, ignoredVersion, force, abis)
            }.getOrNull()
            if (parsed != null) {
                return@runCatching parsed
            }
        }
        val apiBody = fetchJsonWithRedirects(GITHUB_API_URL)
        parseGithubApiFeed(apiBody, currentVersion, ignoredVersion, force, abis)
    }

    internal fun parseGithubApiFeed(
        jsonText: String,
        currentVersion: String,
        ignoredVersion: String?,
        force: Boolean,
        supportedAbis: List<String>,
    ): AppUpdateInfo? {
        val root = JSONObject(jsonText)
        val tag = root.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
        if (tag.isEmpty()) return null
        if (compareSemver(tag, currentVersion) <= 0) return null
        if (!force && ignoredVersion == tag) return null

        val notes = root.optString("body", "")
        val assets = root.optJSONArray("assets") ?: return null
        val prefersArm64 = supportedAbis.any { it == "arm64-v8a" }
        var arm64Asset: JSONObject? = null
        var universalAsset: JSONObject? = null

        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                if (name.contains("arm64", ignoreCase = true)) {
                    arm64Asset = asset
                } else {
                    universalAsset = asset
                }
            }
        }

        val chosen = if (prefersArm64) (arm64Asset ?: universalAsset) else (universalAsset ?: arm64Asset)
        val url = chosen?.optString("browser_download_url", "")?.takeIf { it.isNotBlank() } ?: return null
        val digest = chosen.optString("digest", "").trim()
        val sha = if (digest.startsWith("sha256:", ignoreCase = true)) {
            digest.substringAfter(":").trim().takeIf { it.length == 64 }
        } else null

        return AppUpdateInfo(
            version = tag,
            notes = notes,
            apkUrl = url,
            apkName = chosen.optString("name", "ARGON_${tag}.apk"),
            expectedSha256 = sha,
            sizeBytes = chosen.optLong("size", 0L),
        )
    }

    internal fun parseFeed(
        jsonText: String,
        currentVersion: String,
        ignoredVersion: String?,
        force: Boolean,
        supportedAbis: List<String>,
    ): AppUpdateInfo? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val remoteVersion = root.optString("version", "").trim()
        if (remoteVersion.isEmpty()) return null
        if (compareSemver(remoteVersion, currentVersion) <= 0) return null
        if (!force && ignoredVersion == remoteVersion) return null

        val notes = root.optString("notes", "")
        val assets = root.optJSONArray("assets") ?: return null

        val prefersArm64 = supportedAbis.any { it == "arm64-v8a" }
        var arm64Asset: JSONObject? = null
        var universalAsset: JSONObject? = null

        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val kind = asset.optString("kind")
            val name = asset.optString("name")
            val arch = asset.optString("arch")
            if (kind == "android-apk" || name.endsWith(".apk", ignoreCase = true)) {
                if (arch == "arm64" || name.contains("arm64", ignoreCase = true)) {
                    arm64Asset = asset
                } else {
                    universalAsset = asset
                }
            }
        }

        val chosen = if (prefersArm64) (arm64Asset ?: universalAsset) else (universalAsset ?: arm64Asset)
        if (chosen == null) return null

        val url = chosen.optString("url", "")
        if (url.isBlank()) return null

        return AppUpdateInfo(
            version = remoteVersion,
            notes = notes,
            apkUrl = url,
            apkName = chosen.optString("name", "ARGON_${remoteVersion}.apk"),
            expectedSha256 = chosen.optString("sha256", "").takeIf { it.length == 64 },
            sizeBytes = chosen.optLong("size", 0L),
        )
    }

    internal fun resolveSafeApkDestination(apkUrl: String, apkName: String, updatesDir: File): File {
        require(apkUrl.startsWith("https://", ignoreCase = true)) {
            "Refusing non-HTTPS APK update URL"
        }
        val safeName = File(apkName).name.ifBlank { "ARGON_update.apk" }
        val destFile = File(updatesDir, safeName)
        require(destFile.canonicalPath.startsWith(updatesDir.canonicalPath + File.separator)) {
            "Invalid APK filename"
        }
        return destFile
    }

    fun downloadAndVerifyApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit,
    ): Result<File> = runCatching {
        val updatesDir = File(context.cacheDir, "updates").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val destFile = resolveSafeApkDestination(info.apkUrl, info.apkName, updatesDir)
        val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("Download failed: HTTP $code")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastPct = -1

            conn.inputStream.use { input ->
                destFile.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }

            info.expectedSha256?.let { expected ->
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expected, ignoreCase = true)) {
                    destFile.delete()
                    error("SHA-256 verification failed")
                }
            }
        } finally {
            conn.disconnect()
        }

        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(destFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(destFile.absolutePath, 0)
        }
        if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
            destFile.delete()
            error("Package ID mismatch — refusing install")
        }

        destFile
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            error("Please allow installing unknown apps for ARGON, then tap Download & Install again.")
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
