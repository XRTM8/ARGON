package com.argon.core.bridge

import com.argon.core.format.inferCategoryFromFilename
import com.argon.core.model.DownloadStatus
import com.argon.core.model.DownloadTask
import com.argon.core.model.DownloaderSnapshot
import com.argon.core.model.FlowClipboardEntry
import com.argon.core.model.FlowPeer
import com.argon.core.model.FlowSnapshot
import com.argon.core.model.FlowTransfer
import com.argon.core.model.FlowTransferDirection
import com.argon.core.model.FlowTransferKind
import com.argon.core.model.FlowTransferStatus
import com.argon.core.model.computeDownloadStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface ArgonEngineBridge {
    val downloaderSnapshot: StateFlow<DownloaderSnapshot>
    val flowSnapshot: StateFlow<FlowSnapshot>

    suspend fun addDownload(
        url: String,
        filename: String? = null,
        segments: Int = 8,
        expectedSha256: String? = null,
        headersJson: String? = null,
    ): Result<String>

    suspend fun pauseDownload(id: String): Result<Unit>
    suspend fun resumeDownload(id: String): Result<Unit>
    suspend fun cancelDownload(id: String): Result<Unit>
    suspend fun deleteDownload(id: String, removeFile: Boolean = false): Result<Unit>
    suspend fun retryDownload(id: String): Result<Unit>
    suspend fun refreshDownloadUrl(id: String, newUrl: String): Result<Unit>
    suspend fun clearCompleted(): Result<Int>
    suspend fun setGlobalSpeedLimit(bytesPerSec: Long): Result<Unit>
    suspend fun setTaskPriority(id: String, priority: Int): Result<Unit>

    suspend fun setFlowEnabled(enabled: Boolean): Result<Unit>
    suspend fun connectFlowPeer(address: String): Result<Unit>
    suspend fun pairFlowPeer(peerId: String): Result<Unit>
    suspend fun confirmFlowPairing(pairingId: String, accept: Boolean): Result<Unit>
    suspend fun respondFlowIncoming(requestId: String, accept: Boolean): Result<Unit>
    suspend fun sendFlowFiles(peerId: String, paths: List<String>): Result<Unit>
    suspend fun sendFlowText(peerId: String, text: String): Result<Unit>
    suspend fun cancelFlowTransfer(transferId: String): Result<Unit>
    suspend fun revokeFlowPeer(peerId: String): Result<Unit>
}

enum class FakeBridgePreset {
    EMPTY,
    ACTIVE_SHOWCASE,
}

class FakeArgonEngineBridge(
    preset: FakeBridgePreset = FakeBridgePreset.ACTIVE_SHOWCASE,
) : ArgonEngineBridge {

    private var nextId = 100

    private val _downloaderSnapshot = MutableStateFlow(
        when (preset) {
            FakeBridgePreset.EMPTY -> DownloaderSnapshot()
            FakeBridgePreset.ACTIVE_SHOWCASE -> buildShowcaseDownloaderSnapshot()
        },
    )
    override val downloaderSnapshot: StateFlow<DownloaderSnapshot> = _downloaderSnapshot.asStateFlow()

    private val _flowSnapshot = MutableStateFlow(
        when (preset) {
            FakeBridgePreset.EMPTY -> FlowSnapshot()
            FakeBridgePreset.ACTIVE_SHOWCASE -> buildShowcaseFlowSnapshot()
        },
    )
    override val flowSnapshot: StateFlow<FlowSnapshot> = _flowSnapshot.asStateFlow()

    override suspend fun addDownload(
        url: String,
        filename: String?,
        segments: Int,
        expectedSha256: String?,
        headersJson: String?,
    ): Result<String> {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("URL is empty"))
        val id = "task-${nextId++}"
        val resolvedName = filename?.takeIf { it.isNotBlank() }
            ?: cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "download-$id.bin" }
        val newTask = DownloadTask(
            id = id,
            filename = resolvedName,
            url = cleanUrl,
            originalUrl = cleanUrl,
            status = DownloadStatus.DOWNLOADING,
            downloadedBytes = 0L,
            totalBytes = 128L * 1024L * 1024L,
            speedBytesPerSec = 4.2 * 1024.0 * 1024.0,
            etaSeconds = 30L,
            category = inferCategoryFromFilename(resolvedName),
            chunksCount = segments.coerceIn(1, 32),
            completedChunks = 0,
            checksumExpected = expectedSha256,
        )
        mutateTasks { listOf(newTask) + it }
        return Result.success(id)
    }

    override suspend fun pauseDownload(id: String): Result<Unit> = updateTask(id) {
        it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0.0, etaSeconds = 0L)
    }

    override suspend fun resumeDownload(id: String): Result<Unit> = updateTask(id) {
        it.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null, speedBytesPerSec = 3.5 * 1024.0 * 1024.0)
    }

    override suspend fun cancelDownload(id: String): Result<Unit> = updateTask(id) {
        it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0.0, etaSeconds = 0L)
    }

    override suspend fun deleteDownload(id: String, removeFile: Boolean): Result<Unit> {
        mutateTasks { tasks -> tasks.filterNot { it.id == id } }
        return Result.success(Unit)
    }

    override suspend fun retryDownload(id: String): Result<Unit> = updateTask(id) {
        it.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null, speedBytesPerSec = 5.1 * 1024.0 * 1024.0)
    }

    override suspend fun refreshDownloadUrl(id: String, newUrl: String): Result<Unit> {
        val clean = newUrl.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("New URL is empty"))
        return updateTask(id) {
            it.copy(url = clean, status = DownloadStatus.DOWNLOADING, errorMessage = null, speedBytesPerSec = 6.0 * 1024.0 * 1024.0)
        }
    }

    override suspend fun clearCompleted(): Result<Int> {
        var removed = 0
        mutateTasks { tasks ->
            val kept = tasks.filterNot { it.status == DownloadStatus.COMPLETED }
            removed = tasks.size - kept.size
            kept
        }
        return Result.success(removed)
    }

    override suspend fun setGlobalSpeedLimit(bytesPerSec: Long): Result<Unit> {
        _downloaderSnapshot.update { it.copy(globalSpeedLimitBytesPerSec = bytesPerSec.coerceAtLeast(0L)) }
        return Result.success(Unit)
    }

    override suspend fun setTaskPriority(id: String, priority: Int): Result<Unit> = updateTask(id) {
        it.copy(priority = priority)
    }

    override suspend fun setFlowEnabled(enabled: Boolean): Result<Unit> {
        _flowSnapshot.update { it.copy(enabled = enabled, running = enabled) }
        return Result.success(Unit)
    }

    override suspend fun connectFlowPeer(address: String): Result<Unit> {
        val clean = address.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Address is empty"))
        _flowSnapshot.update { snapshot ->
            val id = "peer-${nextId++}"
            val peer = FlowPeer(id = id, name = "LAN Device ($clean)", address = clean, trusted = false, online = true)
            snapshot.copy(peers = snapshot.peers + peer)
        }
        return Result.success(Unit)
    }

    override suspend fun pairFlowPeer(peerId: String): Result<Unit> {
        _flowSnapshot.update { snapshot ->
            snapshot.copy(
                peers = snapshot.peers.map { if (it.id == peerId) it.copy(isPairingPending = true) else it },
            )
        }
        return Result.success(Unit)
    }

    override suspend fun confirmFlowPairing(pairingId: String, accept: Boolean): Result<Unit> {
        _flowSnapshot.update { snapshot ->
            val pairing = snapshot.pendingPairings.firstOrNull { it.id == pairingId }
            snapshot.copy(
                pendingPairings = snapshot.pendingPairings.filterNot { it.id == pairingId },
                peers = if (accept && pairing != null) {
                    snapshot.peers.map {
                        if (it.name == pairing.peerName) it.copy(trusted = true, isPairingPending = false) else it
                    }
                } else {
                    snapshot.peers
                },
            )
        }
        return Result.success(Unit)
    }

    override suspend fun respondFlowIncoming(requestId: String, accept: Boolean): Result<Unit> {
        _flowSnapshot.update { snapshot ->
            val req = snapshot.incomingRequests.firstOrNull { it.id == requestId }
            val nextTransfers = if (accept && req != null) {
                listOf(
                    FlowTransfer(
                        id = "ft-${nextId++}",
                        peerName = req.peerName,
                        name = req.name,
                        direction = FlowTransferDirection.RECEIVE,
                        kind = req.kind,
                        status = FlowTransferStatus.ACTIVE,
                        bytes = 0L,
                        total = req.size,
                        speedBytesPerSec = 18.0 * 1024.0 * 1024.0,
                    ),
                ) + snapshot.transfers
            } else {
                snapshot.transfers
            }
            snapshot.copy(
                incomingRequests = snapshot.incomingRequests.filterNot { it.id == requestId },
                transfers = nextTransfers,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun sendFlowFiles(peerId: String, paths: List<String>): Result<Unit> {
        val peerName = _flowSnapshot.value.peers.firstOrNull { it.id == peerId }?.name ?: "Peer"
        _flowSnapshot.update { snapshot ->
            val additions = paths.map { path ->
                FlowTransfer(
                    id = "ft-${nextId++}",
                    peerName = peerName,
                    name = path.substringAfterLast('/').substringAfterLast('\\'),
                    direction = FlowTransferDirection.SEND,
                    kind = FlowTransferKind.FILE,
                    status = FlowTransferStatus.ACTIVE,
                    bytes = 0L,
                    total = 64L * 1024L * 1024L,
                    speedBytesPerSec = 24.0 * 1024.0 * 1024.0,
                )
            }
            snapshot.copy(transfers = additions + snapshot.transfers)
        }
        return Result.success(Unit)
    }

    override suspend fun sendFlowText(peerId: String, text: String): Result<Unit> {
        val peerName = _flowSnapshot.value.peers.firstOrNull { it.id == peerId }?.name ?: "Peer"
        _flowSnapshot.update { snapshot ->
            val entry = FlowClipboardEntry(
                id = "cb-${nextId++}",
                peerName = peerName,
                text = text,
                receivedAtEpochMs = 0L,
            )
            snapshot.copy(clipboardHistory = listOf(entry) + snapshot.clipboardHistory)
        }
        return Result.success(Unit)
    }

    override suspend fun cancelFlowTransfer(transferId: String): Result<Unit> {
        _flowSnapshot.update { snapshot ->
            snapshot.copy(
                transfers = snapshot.transfers.map {
                    if (it.id == transferId) it.copy(status = FlowTransferStatus.CANCELLED, speedBytesPerSec = 0.0) else it
                },
            )
        }
        return Result.success(Unit)
    }

    override suspend fun revokeFlowPeer(peerId: String): Result<Unit> {
        _flowSnapshot.update { snapshot ->
            snapshot.copy(
                peers = snapshot.peers.map { if (it.id == peerId) it.copy(trusted = false) else it },
            )
        }
        return Result.success(Unit)
    }

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask): Result<Unit> {
        mutateTasks { tasks -> tasks.map { if (it.id == id) transform(it) else it } }
        return Result.success(Unit)
    }

    private fun mutateTasks(transform: (List<DownloadTask>) -> List<DownloadTask>) {
        _downloaderSnapshot.update { current ->
            val updated = transform(current.tasks)
            current.copy(
                tasks = updated,
                stats = computeDownloadStats(updated, current.stats.speedHistory),
            )
        }
    }

    private fun buildShowcaseDownloaderSnapshot(): DownloaderSnapshot {
        val tasks = listOf(
            DownloadTask(
                id = "task-1",
                filename = "ubuntu-24.04.2-desktop-amd64.iso",
                url = "https://releases.ubuntu.com/24.04/ubuntu-24.04.2-desktop-amd64.iso",
                status = DownloadStatus.DOWNLOADING,
                downloadedBytes = 3_420_000_000L,
                totalBytes = 6_180_000_000L,
                speedBytesPerSec = 28.4 * 1024.0 * 1024.0,
                etaSeconds = 95L,
                category = inferCategoryFromFilename("ubuntu-24.04.2-desktop-amd64.iso"),
                chunksCount = 16,
                completedChunks = 9,
            ),
            DownloadTask(
                id = "task-2",
                filename = "argon-design-system-assets-v4.0-final-archive.zip",
                url = "https://example.com/argon-design-system-assets-v4.0-final-archive.zip",
                status = DownloadStatus.ERROR,
                downloadedBytes = 148_000_000L,
                totalBytes = 420_000_000L,
                errorMessage = "HTTP 403 Forbidden: signed URL expired",
                category = inferCategoryFromFilename("argon-design-system-assets-v4.0-final-archive.zip"),
                chunksCount = 8,
                completedChunks = 3,
            ),
            DownloadTask(
                id = "task-3",
                filename = "keynote-2026-4k-master.mp4",
                url = "https://example.com/keynote-2026-4k-master.mp4",
                status = DownloadStatus.COMPLETED,
                downloadedBytes = 1_850_000_000L,
                totalBytes = 1_850_000_000L,
                category = inferCategoryFromFilename("keynote-2026-4k-master.mp4"),
                chunksCount = 8,
                completedChunks = 8,
                checksumVerified = true,
            ),
        )
        val history = listOf(12.0, 18.4, 21.2, 24.8, 22.1, 27.6, 28.4).map { it * 1024.0 * 1024.0 }
        return DownloaderSnapshot(
            tasks = tasks,
            stats = computeDownloadStats(tasks, history),
            engineReady = true,
        )
    }

    private fun buildShowcaseFlowSnapshot(): FlowSnapshot = FlowSnapshot(
        enabled = true,
        running = true,
        deviceName = "ARGON Desktop",
        listenAddress = "192.168.1.42:41524",
        peers = listOf(
            FlowPeer(id = "peer-1", name = "Pixel 9 Pro", address = "192.168.1.18:41524", trusted = true, online = true),
            FlowPeer(id = "peer-2", name = "MacBook Studio", address = "192.168.1.29:41524", trusted = false, online = true),
        ),
        transfers = listOf(
            FlowTransfer(
                id = "ft-1",
                peerName = "Pixel 9 Pro",
                name = "IMG_20261231_raw_burst.zip",
                direction = FlowTransferDirection.RECEIVE,
                kind = FlowTransferKind.FILE,
                status = FlowTransferStatus.ACTIVE,
                bytes = 84_000_000L,
                total = 210_000_000L,
                speedBytesPerSec = 31.2 * 1024.0 * 1024.0,
            ),
            FlowTransfer(
                id = "ft-2",
                peerName = "Pixel 9 Pro",
                name = "release-notes-v4.pdf",
                direction = FlowTransferDirection.SEND,
                kind = FlowTransferKind.FILE,
                status = FlowTransferStatus.COMPLETED,
                bytes = 4_200_000L,
                total = 4_200_000L,
            ),
            FlowTransfer(
                id = "ft-3",
                peerName = "MacBook Studio",
                name = "build-artifacts.tar.zst",
                direction = FlowTransferDirection.RECEIVE,
                kind = FlowTransferKind.FILE,
                status = FlowTransferStatus.FAILED,
                bytes = 12_000_000L,
                total = 96_000_000L,
                errorMessage = "Transfer rejected by peer",
            ),
        ),
        clipboardHistory = listOf(
            FlowClipboardEntry(
                id = "cb-1",
                peerName = "Pixel 9 Pro",
                text = "https://github.com/otium/argon/releases",
                receivedAtEpochMs = 1_767_200_000_000L,
            ),
        ),
    )
}
