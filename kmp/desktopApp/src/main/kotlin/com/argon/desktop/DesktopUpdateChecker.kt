package com.argon.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class UpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val releaseUrl: String,
    val updateAvailable: Boolean,
)

/**
 * Real GitHub Releases update checker for ARGON Desktop (KMP).
 */
object DesktopUpdateChecker {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/XRTM8/ARGON/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    suspend fun checkLatest(currentVersion: String): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(LATEST_RELEASE_API))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ARGON-Desktop/$currentVersion")
                .GET()
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() !in 200..299) {
                error("GitHub API HTTP ${response.statusCode()}")
            }
            val obj = json.parseToJsonElement(response.body()).jsonObject
            val tagName = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().trim()
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content.orEmpty().trim()
            val latest = tagName.removePrefix("v").removePrefix("V")
            val available = latest.isNotBlank() && compareSemver(latest, currentVersion) > 0

            UpdateCheckResult(
                currentVersion = currentVersion,
                latestVersion = latest.ifBlank { currentVersion },
                releaseUrl = htmlUrl.ifBlank { "https://github.com/XRTM8/ARGON/releases" },
                updateAvailable = available,
            )
        }
    }

    internal fun compareSemver(a: String, b: String): Int {
        val partsA = a.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = b.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
