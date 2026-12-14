package com.argon.mobile

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Log
import com.argon.mobile.network.NsdDiscoveryHelper
import com.argon.mobile.service.ArgonTransferService
import com.argon.mobile.storage.MediaStoreExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import uniffi.argon_mobile_core.ArgonMobileEngine
import uniffi.argon_mobile_core.MobileEventListener
import java.io.File

data class DownloadItem(
    val id: String,
    val filename: String,
    val url: String,
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Double,
    val exportedPath: String? = null,
)

data class FlowPeerItem(
    val id: String,
    val name: String,
    val address: String,
    val trusted: Boolean,
    val online: Boolean,
)

data class FlowPairingItem(
    val id: String,
    val peerName: String,
    val code: String,
)

data class FlowIncomingItem(
    val id: String,
    val peerName: String,
    val name: String,
    val kind: String,
    val size: Long,
)

data class FlowTransferItem(
    val id: String,
    val peerName: String,
    val name: String,
    val direction: String,
    val kind: String,
    val status: String,
    val bytes: Long,
    val total: Long,
    val speed: Double,
)

data class EngineUiState(
    val initialized: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
    val downloads: List<DownloadItem> = emptyList(),
    val flowEnabled: Boolean = false,
    val flowPeers: List<FlowPeerItem> = emptyList(),
    val flowPairings: List<FlowPairingItem> = emptyList(),
    val flowIncoming: List<FlowIncomingItem> = emptyList(),
    val flowTransfers: List<FlowTransferItem> = emptyList(),
    val wifiOnly: Boolean = false,
    val deviceName: String = Build.MODEL ?: "Android",
    val pendingSharedUrl: String? = null,
    val pendingSharedFiles: List<Uri> = emptyList(),
)

object EngineHolder : MobileEventListener {
    private const val TAG = "ArgonEngine"
    private const val PREFS_NAME = "argon_mobile_prefs"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_EXPORTED_IDS = "exported_ids"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var nsdHelper: NsdDiscoveryHelper? = null
    @Volatile
    private var engine: ArgonMobileEngine? = null

    private val exportedMap = mutableMapOf<String, String>()
    private val seenDiscoveredAddrs = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(EngineUiState())
    val uiState: StateFlow<EngineUiState> = _uiState.asStateFlow()

    fun init(context: Context) {
        if (engine != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val wifiOnly = sp.getBoolean(KEY_WIFI_ONLY, false)
        val deviceName = Build.MODEL ?: "Android"
        _uiState.value = _uiState.value.copy(wifiOnly = wifiOnly, deviceName = deviceName)

        nsdHelper = NsdDiscoveryHelper(ctx, deviceName) { addr ->
            if (seenDiscoveredAddrs.add(addr)) {
                scope.launch {
                    runCatching { engine?.flowConnect(addr) }
                }
            }
        }

        scope.launch {
            try {
                val baseDir = ctx.filesDir
                val stateDir = File(baseDir, "downloader_state").apply { mkdirs() }
                val downloadDir = File(baseDir, "downloads_staging").apply { mkdirs() }
                val flowStorageDir = File(baseDir, "flow_state").apply { mkdirs() }
                val flowReceiveDir = File(baseDir, "flow_received").apply { mkdirs() }

                val created = ArgonMobileEngine(
                    stateDir = stateDir.absolutePath,
                    downloadDir = downloadDir.absolutePath,
                    flowStorageDir = flowStorageDir.absolutePath,
                    flowReceiveDir = flowReceiveDir.absolutePath,
                    deviceName = deviceName,
                    listener = this@EngineHolder
                )
                engine = created
                refreshSnapshots()
                _uiState.value = _uiState.value.copy(initialized = true, error = null)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize ArgonMobileEngine", t)
                _uiState.value = _uiState.value.copy(
                    initialized = false,
                    error = t.message ?: "Engine initialization failed"
                )
            }
        }
    }

    override fun onDownloaderEvent(eventJson: String) {
        scope.launch {
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    override fun onFlowEvent(eventJson: String) {
        scope.launch {
            refreshFlowSnapshot()
            syncForegroundService()
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_WIFI_ONLY, enabled)?.apply()
        _uiState.value = _uiState.value.copy(wifiOnly = enabled)
    }

    fun setPendingSharedUrl(url: String?) {
        _uiState.value = _uiState.value.copy(pendingSharedUrl = url)
    }

    fun setPendingSharedFiles(uris: List<Uri>) {
        _uiState.value = _uiState.value.copy(pendingSharedFiles = uris)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, infoMessage = null)
    }

    fun addDownload(url: String, filename: String? = null) {
        if (!checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            try {
                eng.addDownload(url.trim(), filename?.takeIf { it.isNotBlank() })
                refreshDownloaderSnapshot()
                syncForegroundService()
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(error = t.message)
            }
        }
    }

    fun pauseDownload(id: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.pauseDownload(id) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun resumeDownload(id: String) {
        if (!checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.resumeDownload(id, true) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun removeDownload(id: String, deleteFile: Boolean = true) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.removeDownload(id, deleteFile) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun pauseAllDownloads() {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.pauseAll() }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun clearCompletedDownloads() {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.clearCompleted() }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshDownloaderSnapshot()
        }
    }

    fun toggleFlow(enable: Boolean) {
        if (enable && !checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            runCatching {
                if (enable) {
                    seenDiscoveredAddrs.clear()
                    eng.flowStart()
                    nsdHelper?.start()
                } else {
                    nsdHelper?.stop()
                    eng.flowStop()
                }
            }.onFailure {
                _uiState.value = _uiState.value.copy(error = it.message)
            }
            refreshFlowSnapshot()
            syncForegroundService()
        }
    }

    fun connectFlowPeer(address: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowConnect(address.trim()) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun pairPeer(peerId: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowPairPeer(peerId) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun confirmPairing(pairingId: String, accepted: Boolean) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowConfirmPairing(pairingId, accepted) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun respondIncoming(incomingId: String, accepted: Boolean) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowRespondIncoming(incomingId, accepted) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun sendFilesFromUris(peerId: String, uris: List<Uri>) {
        val ctx = appContext ?: return
        val eng = engine ?: return
        if (uris.isEmpty()) return
        scope.launch {
            val stagingDir = File(ctx.cacheDir, "flow_send_staging").apply { mkdirs() }
            val paths = uris.mapNotNull { uri ->
                MediaStoreExporter.copyUriToStaging(ctx, uri, stagingDir)?.absolutePath
            }
            if (paths.isEmpty()) {
                _uiState.value = _uiState.value.copy(error = "Could not read selected files")
                return@launch
            }
            runCatching { eng.flowSendFiles(peerId, paths) }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        infoMessage = "Sending ${paths.size} file(s)...",
                        pendingSharedFiles = emptyList()
                    )
                }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun sendText(peerId: String, text: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowSendText(peerId, text) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun cancelFlowTransfer(transferId: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowCancel(transferId) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    fun revokePeer(peerId: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.flowRevoke(peerId) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshFlowSnapshot()
        }
    }

    private fun checkWifiAllowed(): Boolean {
        if (!_uiState.value.wifiOnly) return true
        val ctx = appContext ?: return true
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(network)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        if (!isWifi) {
            _uiState.value = _uiState.value.copy(
                error = "Wi-Fi Only mode is enabled. Connect to Wi-Fi or disable it in Settings."
            )
        }
        return isWifi
    }

    private fun refreshSnapshots() {
        refreshDownloaderSnapshot()
        refreshFlowSnapshot()
    }

    private fun refreshDownloaderSnapshot() {
        val eng = engine ?: return
        val ctx = appContext
        val exportedSet = prefs?.getStringSet(KEY_EXPORTED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        var exportedAny = false

        runCatching {
            val json = JSONObject(eng.downloaderSnapshotJson())
            val tasksArr = json.optJSONArray("tasks") ?: JSONArray()
            val items = buildList {
                for (i in 0 until tasksArr.length()) {
                    val obj = tasksArr.getJSONObject(i)
                    val id = obj.optString("id")
                    val filename = obj.optString("filename", "file")
                    val status = obj.optString("status", "unknown")

                    if (status.equals("Completed", ignoreCase = true) && ctx != null && id !in exportedSet) {
                        runCatching {
                            val stagingPath = eng.completedDownloadPath(id)
                            val res = MediaStoreExporter.exportToDownloads(ctx, File(stagingPath), filename)
                            res.onSuccess { exportedLoc ->
                                exportedSet.add(id)
                                exportedMap[id] = exportedLoc
                                exportedAny = true
                                _uiState.value = _uiState.value.copy(
                                    infoMessage = "Saved to $exportedLoc"
                                )
                            }
                        }
                    }

                    add(
                        DownloadItem(
                            id = id,
                            filename = filename,
                            url = obj.optString("url"),
                            status = status,
                            downloadedBytes = obj.optLong("downloaded_bytes", 0L),
                            totalBytes = obj.optLong("total_bytes", 0L),
                            speedBytesPerSec = obj.optDouble("speed_bytes_per_sec", 0.0),
                            exportedPath = exportedMap[id],
                        )
                    )
                }
            }
            if (exportedAny) {
                prefs?.edit()?.putStringSet(KEY_EXPORTED_IDS, exportedSet)?.apply()
            }
            _uiState.value = _uiState.value.copy(downloads = items)
        }
    }

    private fun refreshFlowSnapshot() {
        val eng = engine ?: return
        runCatching {
            val json = JSONObject(eng.flowSnapshotJson())
            val enabled = json.optBoolean("enabled", false)

            val peersArr = json.optJSONArray("peers") ?: JSONArray()
            val peers = buildList {
                for (i in 0 until peersArr.length()) {
                    val obj = peersArr.getJSONObject(i)
                    add(
                        FlowPeerItem(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Peer"),
                            address = obj.optString("address"),
                            trusted = obj.optBoolean("trusted", false),
                            online = obj.optBoolean("online", false),
                        )
                    )
                }
            }

            val pairingsArr = json.optJSONArray("pairings") ?: JSONArray()
            val pairings = buildList {
                for (i in 0 until pairingsArr.length()) {
                    val obj = pairingsArr.getJSONObject(i)
                    add(
                        FlowPairingItem(
                            id = obj.optString("id"),
                            peerName = obj.optString("peerName", "Device"),
                            code = obj.optString("code", ""),
                        )
                    )
                }
            }

            val incomingArr = json.optJSONArray("incoming") ?: JSONArray()
            val incoming = buildList {
                for (i in 0 until incomingArr.length()) {
                    val obj = incomingArr.getJSONObject(i)
                    add(
                        FlowIncomingItem(
                            id = obj.optString("id"),
                            peerName = obj.optString("peerName", "Device"),
                            name = obj.optString("name", "Item"),
                            kind = obj.optString("kind", "file"),
                            size = obj.optLong("size", 0L),
                        )
                    )
                }
            }

            val transfersArr = json.optJSONArray("transfers") ?: JSONArray()
            val transfers = buildList {
                for (i in 0 until transfersArr.length()) {
                    val obj = transfersArr.getJSONObject(i)
                    add(
                        FlowTransferItem(
                            id = obj.optString("id"),
                            peerName = obj.optString("peerName", "Device"),
                            name = obj.optString("name", "Transfer"),
                            direction = obj.optString("direction", ""),
                            kind = obj.optString("kind", "file"),
                            status = obj.optString("status", ""),
                            bytes = obj.optLong("bytes", 0L),
                            total = obj.optLong("total", 0L),
                            speed = obj.optDouble("speed", 0.0),
                        )
                    )
                }
            }

            _uiState.value = _uiState.value.copy(
                flowEnabled = enabled,
                flowPeers = peers,
                flowPairings = pairings,
                flowIncoming = incoming,
                flowTransfers = transfers,
            )
        }
    }

    private fun syncForegroundService() {
        val ctx = appContext ?: return
        val eng = engine ?: return
        val state = _uiState.value
        val activeDownloads = state.downloads.filter {
            it.status.equals("Downloading", ignoreCase = true)
        }
        val activeFlow = state.flowEnabled || state.flowTransfers.any {
            it.status == "active" || it.status == "pending"
        }

        if (eng.hasActiveDownloads() || activeFlow) {
            val top = activeDownloads.firstOrNull()
            val (title, text, progress) = if (top != null) {
                val pct = if (top.totalBytes > 0) {
                    ((top.downloadedBytes * 100) / top.totalBytes).toInt().coerceIn(0, 100)
                } else null
                val speedStr = formatRate(top.speedBytesPerSec)
                Triple(
                    top.filename,
                    "${activeDownloads.size} active • $speedStr",
                    pct
                )
            } else {
                Triple("ARGON Flow v2 Active", "Local encrypted sharing ready", null)
            }
            ArgonTransferService.startOrUpdate(ctx, title, text, progress)
        } else {
            ArgonTransferService.stop(ctx)
        }
    }

    private fun formatRate(bytesPerSec: Double): String {
        if (bytesPerSec <= 0.0) return "0 B/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB/s", kb)
        return String.format("%.1f MB/s", kb / 1024.0)
    }
}
