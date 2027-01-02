package com.argon.core.bridge

import com.argon.core.model.DownloaderSnapshot
import com.argon.core.model.FlowSnapshot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Pure Kotlin contract mirroring `uniffi.argon_mobile_core.ArgonMobileEngine`.
 * Platform hosts (JVM Desktop via JNA / Android via JNI) supply a thin adapter
 * so `RealArgonEngineBridge` stays 100% shared and unit-testable in `commonMain`.
 */
interface ArgonNativeEngineAdapter {
    fun downloaderSnapshotJson(): String
    fun addDownload(
        url: String,
        filename: String?,
        segments: Int,
        expectedSha256: String?,
        headersJson: String? = null,
    ): String
    fun pauseDownload(id: String)
    fun resumeDownload(id: String, force: Boolean)
    fun removeDownload(id: String, deleteFile: Boolean)
    fun restartDownload(id: String)
    fun refreshDownloadUrl(id: String, newUrl: String)
    fun clearCompleted(): Int
    fun updateSettingsJson(patchJson: String): String
    fun setTaskPriority(id: String, priority: Int)

    fun flowSnapshotJson(): String
    fun flowStart()
    fun flowStop()
    fun flowConnect(address: String)
    fun flowPairPeer(id: String)
    fun flowConfirmPairing(id: String, accepted: Boolean)
    fun flowRespondIncoming(id: String, accepted: Boolean)
    fun flowSendFiles(peerId: String, paths: List<String>)
    fun flowSendText(peerId: String, text: String)
    fun flowCancel(id: String)
    fun flowRevoke(id: String)
    fun flowRemoveTransfer(id: String) {}
    fun flowClearFinished(): Int = 0
    fun shutdown() {}
}

class RealArgonEngineBridge(
    private val native: ArgonNativeEngineAdapter,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val pollIntervalActiveMs: Long = 500L,
    private val pollIntervalIdleMs: Long = 2_000L,
) : ArgonEngineBridge {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val refreshMutex = Mutex()
    private var pollJob: Job? = null

    private val _downloaderSnapshot = MutableStateFlow(DownloaderSnapshot())
    override val downloaderSnapshot: StateFlow<DownloaderSnapshot> = _downloaderSnapshot.asStateFlow()

    private val _flowSnapshot = MutableStateFlow(FlowSnapshot())
    override val flowSnapshot: StateFlow<FlowSnapshot> = _flowSnapshot.asStateFlow()

    init {
        refreshAllSync()
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                refreshAllSync()
                val busy = _downloaderSnapshot.value.stats.activeCount > 0 ||
                    _flowSnapshot.value.transfers.any { !it.isTerminal }
                delay(if (busy) pollIntervalActiveMs else pollIntervalIdleMs)
            }
        }
    }

    fun close() {
        pollJob?.cancel()
        runCatching { native.shutdown() }
    }

    fun refreshAllSync() {
        if (!refreshMutex.tryLock()) return
        try {
            runCatching {
                val prevHistory = _downloaderSnapshot.value.stats.speedHistory
                val snap = ArgonSnapshotParser.parseDownloaderSnapshot(native.downloaderSnapshotJson(), prevHistory)
                _downloaderSnapshot.value = snap
            }.onFailure { err ->
                _downloaderSnapshot.value = _downloaderSnapshot.value.copy(lastError = err.message)
            }

            runCatching {
                val snap = ArgonSnapshotParser.parseFlowSnapshot(native.flowSnapshotJson())
                _flowSnapshot.value = snap
            }.onFailure { err ->
                _flowSnapshot.value = _flowSnapshot.value.copy(lastError = err.message)
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    suspend fun syncEngineSettings(
        downloadDirectory: String,
        maxConcurrentDownloads: Int,
        globalSpeedLimitBytes: Long,
    ): Result<Unit> = runEngine {
        val patch = buildJsonObject {
            if (downloadDirectory.isNotBlank()) put("defaultDirectory", downloadDirectory.trim())
            put("maxConcurrentDownloads", maxConcurrentDownloads.coerceIn(1, 16))
            put("globalSpeedLimitBytes", globalSpeedLimitBytes.coerceAtLeast(0L))
        }.toString()
        native.updateSettingsJson(patch)
        Unit
    }

    private suspend fun <T> runEngine(block: () -> T): Result<T> = withContext(ioDispatcher) {
        runCatching {
            val value = block()
            refreshAllSync()
            value
        }
    }

    override suspend fun addDownload(
        url: String,
        filename: String?,
        segments: Int,
        expectedSha256: String?,
        headersJson: String?,
    ): Result<String> = runEngine {
        native.addDownload(
            url = url.trim(),
            filename = filename?.takeIf { it.isNotBlank() },
            segments = segments.coerceIn(1, 32),
            expectedSha256 = expectedSha256,
            headersJson = headersJson?.takeIf { it.isNotBlank() },
        )
    }

    override suspend fun pauseDownload(id: String): Result<Unit> = runEngine { native.pauseDownload(id) }
    override suspend fun resumeDownload(id: String): Result<Unit> = runEngine { native.resumeDownload(id, force = false) }
    override suspend fun cancelDownload(id: String): Result<Unit> = runEngine { native.pauseDownload(id) }
    override suspend fun deleteDownload(id: String, removeFile: Boolean): Result<Unit> =
        runEngine { native.removeDownload(id, removeFile) }
    override suspend fun retryDownload(id: String): Result<Unit> = runEngine { native.restartDownload(id) }
    override suspend fun refreshDownloadUrl(id: String, newUrl: String): Result<Unit> =
        runEngine { native.refreshDownloadUrl(id, newUrl.trim()) }
    override suspend fun clearCompleted(): Result<Int> = runEngine { native.clearCompleted() }

    override suspend fun setGlobalSpeedLimit(bytesPerSec: Long): Result<Unit> = runEngine {
        val patch = buildJsonObject {
            put("globalSpeedLimitBytes", bytesPerSec.coerceAtLeast(0L))
        }.toString()
        native.updateSettingsJson(patch)
        Unit
    }

    override suspend fun setTaskPriority(id: String, priority: Int): Result<Unit> =
        runEngine { native.setTaskPriority(id, priority) }

    override suspend fun setFlowEnabled(enabled: Boolean): Result<Unit> = runEngine {
        if (enabled) native.flowStart() else native.flowStop()
    }

    override suspend fun connectFlowPeer(address: String): Result<Unit> =
        runEngine { native.flowConnect(address.trim()) }

    override suspend fun pairFlowPeer(peerId: String): Result<Unit> =
        runEngine { native.flowPairPeer(peerId) }

    override suspend fun confirmFlowPairing(pairingId: String, accept: Boolean): Result<Unit> =
        runEngine { native.flowConfirmPairing(pairingId, accept) }

    override suspend fun respondFlowIncoming(requestId: String, accept: Boolean): Result<Unit> =
        runEngine { native.flowRespondIncoming(requestId, accept) }

    override suspend fun sendFlowFiles(peerId: String, paths: List<String>): Result<Unit> =
        runEngine { native.flowSendFiles(peerId, paths) }

    override suspend fun sendFlowText(peerId: String, text: String): Result<Unit> =
        runEngine { native.flowSendText(peerId, text) }

    override suspend fun cancelFlowTransfer(transferId: String): Result<Unit> =
        runEngine { native.flowCancel(transferId) }

    override suspend fun revokeFlowPeer(peerId: String): Result<Unit> =
        runEngine { native.flowRevoke(peerId) }
}
