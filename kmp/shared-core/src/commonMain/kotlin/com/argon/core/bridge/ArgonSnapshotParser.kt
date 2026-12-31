package com.argon.core.bridge

import com.argon.core.format.inferCategoryFromFilename
import com.argon.core.model.DownloadStatus
import com.argon.core.model.DownloadTask
import com.argon.core.model.DownloaderSnapshot
import com.argon.core.model.FlowClipboardEntry
import com.argon.core.model.FlowIncomingRequest
import com.argon.core.model.FlowPairingRequest
import com.argon.core.model.FlowPeer
import com.argon.core.model.FlowSnapshot
import com.argon.core.model.FlowTransfer
import com.argon.core.model.FlowTransferDirection
import com.argon.core.model.FlowTransferKind
import com.argon.core.model.FlowTransferStatus
import com.argon.core.model.MediaCategory
import com.argon.core.model.computeDownloadStats
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object ArgonSnapshotParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseDownloaderSnapshot(
        rawJson: String,
        previousSpeedHistory: List<Double> = emptyList(),
    ): DownloaderSnapshot {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return DownloaderSnapshot()

        val tasksArr = root["tasks"] as? JsonArray ?: JsonArray(emptyList())
        val tasks = tasksArr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            parseDownloadTask(obj)
        }

        val statsObj = root["stats"] as? JsonObject
        val speedLimit = statsObj.longValue("speedLimitBytesPerSec")
            ?: root.longValue("globalSpeedLimitBytesPerSec")
            ?: 0L

        val baseStats = computeDownloadStats(tasks, previousSpeedHistory)
        val mergedStats = if (statsObj != null) {
            baseStats.copy(
                activeCount = statsObj.intValue("activeCount") ?: baseStats.activeCount,
                queuedCount = statsObj.intValue("queuedCount") ?: baseStats.queuedCount,
                completedCount = statsObj.intValue("completedCount") ?: baseStats.completedCount,
                totalDownloadedBytes = statsObj.longValue("totalBytesDownloaded") ?: baseStats.totalDownloadedBytes,
                totalSpeedBytesPerSec = statsObj.doubleValue("currentTotalSpeed") ?: baseStats.totalSpeedBytesPerSec,
            )
        } else {
            baseStats
        }

        return DownloaderSnapshot(
            tasks = tasks,
            stats = mergedStats,
            globalSpeedLimitBytesPerSec = speedLimit.coerceAtLeast(0L),
            engineReady = true,
            lastError = root.stringValue("lastError"),
        )
    }

    fun parseFlowSnapshot(rawJson: String): FlowSnapshot {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return FlowSnapshot()

        val enabled = root.boolValue("enabled") ?: false
        val port = root.intValue("port") ?: 54127
        val addresses = (root["addresses"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.content.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()
        val listenAddress = addresses.firstOrNull()?.let { "$it:$port" } ?: "127.0.0.1:$port"

        val peers = (root["peers"] as? JsonArray)?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            FlowPeer(
                id = obj.stringValue("id") ?: return@mapNotNull null,
                name = obj.stringValue("name") ?: "Peer",
                address = obj.stringValue("address").orEmpty(),
                trusted = obj.boolValue("trusted") ?: false,
                online = obj.boolValue("online") ?: false,
            )
        } ?: emptyList()

        val pairings = (root["pairings"] as? JsonArray)?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            FlowPairingRequest(
                id = obj.stringValue("id") ?: return@mapNotNull null,
                peerName = obj.stringValue("peerName") ?: obj.stringValue("peer_name") ?: "Peer",
                code = obj.stringValue("code").orEmpty(),
            )
        } ?: emptyList()

        val incoming = (root["incoming"] as? JsonArray)?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val kindRaw = obj.stringValue("kind").orEmpty().lowercase()
            FlowIncomingRequest(
                id = obj.stringValue("id") ?: return@mapNotNull null,
                peerName = obj.stringValue("peerName") ?: obj.stringValue("peer_name") ?: "Peer",
                name = obj.stringValue("name").orEmpty(),
                kind = if (kindRaw == "text") FlowTransferKind.TEXT else FlowTransferKind.FILE,
                size = obj.longValue("size") ?: 0L,
            )
        } ?: emptyList()

        val transfers = (root["transfers"] as? JsonArray)?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            parseFlowTransfer(obj)
        } ?: emptyList()

        val clipboard = (root["clipboard"] as? JsonArray)?.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            FlowClipboardEntry(
                id = obj.stringValue("id") ?: return@mapNotNull null,
                peerName = obj.stringValue("peerName") ?: obj.stringValue("peer_name") ?: "Peer",
                text = obj.stringValue("text").orEmpty(),
                receivedAtEpochMs = obj.longValue("receivedAt") ?: obj.longValue("received_at") ?: 0L,
            )
        } ?: emptyList()

        return FlowSnapshot(
            enabled = enabled,
            running = enabled,
            deviceName = root.stringValue("name") ?: "ARGON Device",
            listenAddress = listenAddress,
            peers = peers,
            pendingPairings = pairings,
            incomingRequests = incoming,
            transfers = transfers,
            clipboardHistory = clipboard,
            lastError = root.stringValue("lastError") ?: root.stringValue("error"),
        )
    }

    private fun parseDownloadTask(obj: JsonObject): DownloadTask? {
        val id = obj.stringValue("id") ?: return null
        val url = obj.stringValue("url").orEmpty()
        val filename = obj.stringValue("filename").orEmpty().ifBlank { "download-$id" }
        val status = when (obj.stringValue("status").orEmpty().lowercase()) {
            "downloading", "running", "active" -> DownloadStatus.DOWNLOADING
            "paused" -> DownloadStatus.PAUSED
            "completed", "done" -> DownloadStatus.COMPLETED
            "error", "failed" -> DownloadStatus.ERROR
            "cancelled", "canceled" -> DownloadStatus.CANCELLED
            else -> DownloadStatus.QUEUED
        }
        val category = when (obj.stringValue("category").orEmpty().lowercase()) {
            "video" -> MediaCategory.VIDEO
            "audio", "music" -> MediaCategory.AUDIO
            "archive", "compressed" -> MediaCategory.ARCHIVE
            "document", "docs" -> MediaCategory.DOCUMENT
            "software", "program", "app" -> MediaCategory.SOFTWARE
            "image", "photo" -> MediaCategory.IMAGE
            else -> inferCategoryFromFilename(filename)
        }
        val chunksArr = obj["chunks"] as? JsonArray
        val completedChunks = chunksArr?.count { chunk ->
            (chunk as? JsonObject)?.boolValue("completed") == true
        } ?: 0
        val checksumObj = obj["checksum"] as? JsonObject
        val mediaObj = obj["mediaInfo"] as? JsonObject

        return DownloadTask(
            id = id,
            filename = filename,
            url = url,
            originalUrl = obj.stringValue("originalUrl") ?: url,
            savePath = obj.stringValue("savePath").orEmpty(),
            status = status,
            downloadedBytes = obj.longValue("downloadedBytes") ?: 0L,
            totalBytes = obj.longValue("totalBytes") ?: 0L,
            speedBytesPerSec = obj.doubleValue("speedBytesPerSec") ?: 0.0,
            etaSeconds = obj.longValue("etaSeconds") ?: 0L,
            errorMessage = obj.stringValue("errorMessage"),
            category = category,
            chunksCount = chunksArr?.size ?: obj.intValue("requestedSegments") ?: 8,
            completedChunks = completedChunks,
            priority = obj.intValue("queuePriority") ?: 0,
            queueName = obj.stringValue("queueId") ?: "default",
            resumeNotice = obj.stringValue("resumeNotice"),
            checksumExpected = checksumObj?.stringValue("expected"),
            checksumActual = checksumObj?.stringValue("actual"),
            checksumVerified = checksumObj?.boolValue("verified"),
            createdAtEpochMs = obj.longValue("createdAt") ?: 0L,
            updatedAtEpochMs = obj.longValue("completedAt") ?: obj.longValue("createdAt") ?: 0L,
            mediaTitle = mediaObj?.stringValue("title"),
            mediaQuality = mediaObj?.stringValue("quality"),
            isAudioOnly = mediaObj?.boolValue("isAudioOnly") ?: false,
        )
    }

    private fun parseFlowTransfer(obj: JsonObject): FlowTransfer? {
        val id = obj.stringValue("id") ?: return null
        val directionRaw = obj.stringValue("direction").orEmpty().lowercase()
        val kindRaw = obj.stringValue("kind").orEmpty().lowercase()
        val status = when (obj.stringValue("status").orEmpty().lowercase()) {
            "active", "running", "sending", "receiving" -> FlowTransferStatus.ACTIVE
            "completed", "done" -> FlowTransferStatus.COMPLETED
            "error", "failed" -> FlowTransferStatus.FAILED
            "cancelled", "canceled" -> FlowTransferStatus.CANCELLED
            else -> FlowTransferStatus.PENDING
        }
        return FlowTransfer(
            id = id,
            peerName = obj.stringValue("peerName") ?: obj.stringValue("peer_name") ?: "Peer",
            name = obj.stringValue("name").orEmpty(),
            direction = if (directionRaw == "send" || directionRaw == "outgoing") {
                FlowTransferDirection.SEND
            } else {
                FlowTransferDirection.RECEIVE
            },
            kind = if (kindRaw == "text") FlowTransferKind.TEXT else FlowTransferKind.FILE,
            status = status,
            bytes = obj.longValue("bytes") ?: 0L,
            total = obj.longValue("total") ?: 0L,
            speedBytesPerSec = obj.doubleValue("speed") ?: 0.0,
            errorMessage = obj.stringValue("error"),
            createdAtEpochMs = obj.longValue("createdAt") ?: 0L,
        )
    }

    private fun JsonObject?.stringValue(key: String): String? =
        this?.get(key)?.jsonPrimitive?.content?.takeUnless { it == "null" }

    private fun JsonObject?.longValue(key: String): Long? =
        this?.get(key)?.jsonPrimitive?.longOrNull

    private fun JsonObject?.intValue(key: String): Int? =
        this?.get(key)?.jsonPrimitive?.intOrNull

    private fun JsonObject?.doubleValue(key: String): Double? =
        this?.get(key)?.jsonPrimitive?.doubleOrNull

    private fun JsonObject?.boolValue(key: String): Boolean? =
        this?.get(key)?.jsonPrimitive?.booleanOrNull
}
