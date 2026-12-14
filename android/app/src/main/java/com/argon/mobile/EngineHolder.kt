package com.argon.mobile

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Log
import com.argon.mobile.network.NsdDiscoveryHelper
import com.argon.mobile.service.ArgonTransferService
import com.argon.mobile.storage.ExportedFile
import com.argon.mobile.storage.MediaStoreExporter
import com.argon.mobile.ui.AppLang
import com.argon.mobile.update.AppUpdateInfo
import com.argon.mobile.update.UpdateChecker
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
    val exported: ExportedFile? = null,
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
    val exported: ExportedFile? = null,
)

data class FlowClipboardItem(
    val id: String,
    val peerName: String,
    val text: String,
    val receivedAt: Long,
)

data class EngineSettingsUi(
    val maxConcurrent: Int = 3,
    val defaultSegments: Int = 8,
    val globalSpeedLimitBytes: Long = 0L,
)

data class EngineUiState(
    val initialized: Boolean = false,
    val appVersion: String = "3.2.0",
    val lang: AppLang = AppLang.AR,
    val error: String? = null,
    val infoMessage: String? = null,
    val downloads: List<DownloadItem> = emptyList(),
    val flowEnabled: Boolean = false,
    val flowPort: Int = 54127,
    val flowAddresses: List<String> = emptyList(),
    val flowPeers: List<FlowPeerItem> = emptyList(),
    val flowPairings: List<FlowPairingItem> = emptyList(),
    val flowIncoming: List<FlowIncomingItem> = emptyList(),
    val flowTransfers: List<FlowTransferItem> = emptyList(),
    val flowClipboard: List<FlowClipboardItem> = emptyList(),
    val wifiOnly: Boolean = false,
    val customFolderUri: Uri? = null,
    val engineSettings: EngineSettingsUi = EngineSettingsUi(),
    val deviceName: String = Build.MODEL ?: "Android",
    val pendingSharedUrl: String? = null,
    val pendingSharedFiles: List<Uri> = emptyList(),
    val availableUpdate: AppUpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateCheckedOnce: Boolean = false,
    val updateCheckError: String? = null,
    val updateDownloading: Boolean = false,
    val updateDownloadProgress: Int = 0,
)

object EngineHolder : MobileEventListener {
    private const val TAG = "ArgonEngine"
    private const val PREFS_NAME = "argon_mobile_prefs"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_LANG = "app_lang"
    private const val KEY_CUSTOM_FOLDER = "custom_folder_uri"
    private const val KEY_EXPORTED_IDS = "exported_ids"
    private const val KEY_EXPORTED_FLOW_IDS = "exported_flow_ids"
    private const val KEY_EXPORTED_DOWNLOAD_MAP = "exported_download_map"
    private const val KEY_EXPORTED_FLOW_MAP = "exported_flow_map"
    private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
    private const val KEY_IGNORED_UPDATE_VERSION = "ignored_update_version"
    private const val UPDATE_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var nsdHelper: NsdDiscoveryHelper? = null
    @Volatile
    private var engine: ArgonMobileEngine? = null
    @Volatile
    private var initializing = false
    private val initLock = Any()
    private val exportLock = Any()

    private val exportedDownloadMap = mutableMapOf<String, ExportedFile>()
    private val exportedFlowMap = mutableMapOf<String, ExportedFile>()
    private val seenDiscoveredAddrs = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(EngineUiState())
    val uiState: StateFlow<EngineUiState> = _uiState.asStateFlow()

    fun init(context: Context) {
        synchronized(initLock) {
            if (engine != null || initializing) return
            initializing = true
        }
        val ctx = context.applicationContext
        appContext = ctx
        val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        loadExportedMap(sp, KEY_EXPORTED_DOWNLOAD_MAP, exportedDownloadMap)
        loadExportedMap(sp, KEY_EXPORTED_FLOW_MAP, exportedFlowMap)

        val wifiOnly = sp.getBoolean(KEY_WIFI_ONLY, false)
        val lang = if (sp.getString(KEY_LANG, "AR") == "EN") AppLang.EN else AppLang.AR
        val customFolder = sp.getString(KEY_CUSTOM_FOLDER, null)?.let { Uri.parse(it) }
        val deviceName = Build.MODEL ?: "Android"
        val currentVersion = runCatching {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "3.2.0"
        }.getOrDefault("3.2.0")

        _uiState.value = _uiState.value.copy(
            appVersion = currentVersion,
            wifiOnly = wifiOnly,
            lang = lang,
            customFolderUri = customFolder,
            deviceName = deviceName,
        )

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
                refreshEngineSettings()
                _uiState.value = _uiState.value.copy(initialized = true, error = null)

                val lastCheck = sp.getLong(KEY_LAST_UPDATE_CHECK, 0L)
                if (System.currentTimeMillis() - lastCheck >= UPDATE_CHECK_INTERVAL_MS) {
                    checkForUpdates(force = false)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize ArgonMobileEngine", t)
                _uiState.value = _uiState.value.copy(
                    initialized = false,
                    error = t.message ?: "Engine initialization failed"
                )
            } finally {
                initializing = false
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

    fun toggleLanguage() {
        val next = if (_uiState.value.lang == AppLang.AR) AppLang.EN else AppLang.AR
        prefs?.edit()?.putString(KEY_LANG, next.name)?.apply()
        _uiState.value = _uiState.value.copy(lang = next)
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_WIFI_ONLY, enabled)?.apply()
        _uiState.value = _uiState.value.copy(wifiOnly = enabled)
    }

    fun setCustomFolderUri(uri: Uri?) {
        val ctx = appContext
        if (uri != null && ctx != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                ctx.contentResolver.takePersistableUriPermission(uri, flags)
            }
            prefs?.edit()?.putString(KEY_CUSTOM_FOLDER, uri.toString())?.apply()
        } else {
            prefs?.edit()?.remove(KEY_CUSTOM_FOLDER)?.apply()
        }
        _uiState.value = _uiState.value.copy(customFolderUri = uri)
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

    fun showInfo(msg: String) {
        _uiState.value = _uiState.value.copy(infoMessage = msg)
    }

    fun cleanUrl(raw: String): String {
        val eng = engine ?: return raw.trim()
        return runCatching { eng.cleanUrl(raw.trim()) }.getOrDefault(raw.trim())
    }

    fun addDownload(
        url: String,
        filename: String? = null,
        segmentCount: Int? = null,
        expectedSha256: String? = null,
        headersJson: String? = null,
    ) {
        if (!checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            try {
                eng.addDownloadAdvanced(
                    url = url.trim(),
                    filename = filename?.takeIf { it.isNotBlank() },
                    segmentCount = segmentCount?.toUInt(),
                    expectedSha256 = expectedSha256?.takeIf { it.isNotBlank() },
                    headersJson = headersJson?.takeIf { it.isNotBlank() },
                )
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

    fun batchPause(ids: Set<String>) {
        val eng = engine ?: return
        scope.launch {
            ids.forEach { runCatching { eng.pauseDownload(it) } }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun batchResume(ids: Set<String>) {
        if (!checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            ids.forEach { runCatching { eng.resumeDownload(it, true) } }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun batchRemove(ids: Set<String>) {
        val eng = engine ?: return
        scope.launch {
            ids.forEach { runCatching { eng.removeDownload(it, true) } }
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

    fun updateEngineSettings(maxConcurrent: Int, defaultSegments: Int, speedLimitMbps: Double) {
        val eng = engine ?: return
        scope.launch {
            val bytesLimit = if (speedLimitMbps <= 0.0) 0L else (speedLimitMbps * 1024.0 * 1024.0).toLong()
            val patch = JSONObject().apply {
                put("maxConcurrentDownloads", maxConcurrent.coerceIn(1, 16))
                put("defaultSegmentCount", defaultSegments.coerceIn(1, 16))
                put("globalSpeedLimitBytes", bytesLimit)
            }
            runCatching { eng.updateSettingsJson(patch.toString()) }
                .onSuccess {
                    refreshEngineSettings()
                    _uiState.value = _uiState.value.copy(infoMessage = "✓")
                }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    fun openExported(exported: ExportedFile) {
        val ctx = appContext ?: return
        val uri = exported.uri ?: return
        MediaStoreExporter.openUri(ctx, uri, exported.mimeType)
            .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
    }

    fun shareExported(exported: ExportedFile) {
        val ctx = appContext ?: return
        val uri = exported.uri ?: return
        MediaStoreExporter.shareUri(ctx, uri, exported.mimeType)
            .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
    }

    fun toggleFlow(enable: Boolean) {
        if (enable && !checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            runCatching {
                if (enable) {
                    seenDiscoveredAddrs.clear()
                    eng.flowStart()
                    refreshFlowSnapshot()
                    nsdHelper?.start(_uiState.value.flowPort)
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
            try {
                eng.flowSendFiles(peerId, paths)
                _uiState.value = _uiState.value.copy(pendingSharedFiles = emptyList())
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(error = t.message)
            } finally {
                paths.forEach { runCatching { File(it).delete() } }
            }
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

    fun checkForUpdates(force: Boolean) {
        if (_uiState.value.updateChecking) return
        val currentVersion = _uiState.value.appVersion
        val ignored = prefs?.getString(KEY_IGNORED_UPDATE_VERSION, null)
        _uiState.value = _uiState.value.copy(updateChecking = true, updateCheckError = null)
        scope.launch {
            prefs?.edit()?.putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis())?.apply()
            val result = UpdateChecker.checkForUpdate(currentVersion, ignored, force)
            result.onSuccess { info ->
                _uiState.value = _uiState.value.copy(
                    availableUpdate = info,
                    updateChecking = false,
                    updateCheckedOnce = true,
                    updateCheckError = null,
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    updateChecking = false,
                    updateCheckedOnce = false,
                    updateCheckError = err.message ?: "Update check failed",
                    error = if (force) err.message else _uiState.value.error,
                )
            }
        }
    }

    fun ignoreAvailableUpdate() {
        val ver = _uiState.value.availableUpdate?.version ?: return
        prefs?.edit()?.putString(KEY_IGNORED_UPDATE_VERSION, ver)?.apply()
        _uiState.value = _uiState.value.copy(availableUpdate = null)
    }

    fun downloadAndInstallUpdate() {
        val ctx = appContext ?: return
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.updateDownloading) return
        _uiState.value = _uiState.value.copy(updateDownloading = true, updateDownloadProgress = 0)
        scope.launch {
            val res = UpdateChecker.downloadAndVerifyApk(ctx, info) { pct ->
                _uiState.value = _uiState.value.copy(updateDownloadProgress = pct)
            }
            res.onSuccess { apkFile ->
                _uiState.value = _uiState.value.copy(updateDownloading = false, updateDownloadProgress = 100)
                UpdateChecker.launchInstaller(ctx, apkFile)
                    .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    updateDownloading = false,
                    error = err.message ?: "Update download failed"
                )
            }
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
                error = "Wi-Fi Only mode is enabled"
            )
        }
        return isWifi
    }

    private fun refreshSnapshots() {
        refreshDownloaderSnapshot()
        refreshFlowSnapshot()
    }

    private fun refreshEngineSettings() {
        val eng = engine ?: return
        runCatching {
            val json = JSONObject(eng.settingsJson())
            _uiState.value = _uiState.value.copy(
                engineSettings = EngineSettingsUi(
                    maxConcurrent = json.optInt("maxConcurrentDownloads", 3),
                    defaultSegments = json.optInt("defaultSegmentCount", 8),
                    globalSpeedLimitBytes = json.optLong("globalSpeedLimitBytes", 0L),
                )
            )
        }
    }

    private fun refreshDownloaderSnapshot() {
        val eng = engine ?: return
        val ctx = appContext
        val customTree = _uiState.value.customFolderUri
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

                    if (status.equals("Completed", ignoreCase = true) && ctx != null) {
                        synchronized(exportLock) {
                            if (id !in exportedSet || exportedDownloadMap[id] == null) {
                                runCatching {
                                    val stagingPath = eng.completedDownloadPath(id)
                                    if (File(stagingPath).exists()) {
                                        MediaStoreExporter.exportFile(ctx, File(stagingPath), filename, customTree)
                                            .onSuccess { exported ->
                                                exportedSet.add(id)
                                                exportedDownloadMap[id] = exported
                                                exportedAny = true
                                            }
                                    }
                                }
                            }
                        }
                    }

                    add(
                        DownloadItem(
                            id = id,
                            filename = filename,
                            url = obj.optString("url"),
                            status = status,
                            downloadedBytes = obj.optLong("downloadedBytes", 0L),
                            totalBytes = obj.optLong("totalBytes", 0L),
                            speedBytesPerSec = obj.optDouble("speedBytesPerSec", 0.0),
                            exported = exportedDownloadMap[id],
                        )
                    )
                }
            }
            if (exportedAny) {
                prefs?.edit()?.putStringSet(KEY_EXPORTED_IDS, exportedSet)?.apply()
                prefs?.let { saveExportedMap(it, KEY_EXPORTED_DOWNLOAD_MAP, exportedDownloadMap) }
            }
            _uiState.value = _uiState.value.copy(downloads = items)
        }
    }

    private fun refreshFlowSnapshot() {
        val eng = engine ?: return
        val ctx = appContext
        val customTree = _uiState.value.customFolderUri
        val exportedFlowSet = prefs?.getStringSet(KEY_EXPORTED_FLOW_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        var exportedAny = false

        runCatching {
            val json = JSONObject(eng.flowSnapshotJson())
            val enabled = json.optBoolean("enabled", false)
            val port = json.optInt("port", 54127)

            val addrsArr = json.optJSONArray("addresses") ?: JSONArray()
            val addrs = buildList {
                for (i in 0 until addrsArr.length()) {
                    addrsArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }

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
                    val id = obj.optString("id")
                    val name = obj.optString("name", "Transfer")
                    val direction = obj.optString("direction", "")
                    val kind = obj.optString("kind", "file")
                    val status = obj.optString("status", "")
                    val rawPath = obj.optString("path", "")

                    if (status == "completed" && kind == "file" &&
                        (direction == "receive" || direction == "in" || direction == "incoming") &&
                        rawPath.isNotBlank() && ctx != null
                    ) {
                        synchronized(exportLock) {
                            if (id !in exportedFlowSet || exportedFlowMap[id] == null) {
                                val srcFile = File(rawPath)
                                if (srcFile.exists()) {
                                    MediaStoreExporter.exportFile(ctx, srcFile, name, customTree)
                                        .onSuccess { exported ->
                                            exportedFlowSet.add(id)
                                            exportedFlowMap[id] = exported
                                            exportedAny = true
                                        }
                                }
                            }
                        }
                    }

                    add(
                        FlowTransferItem(
                            id = id,
                            peerName = obj.optString("peerName", "Device"),
                            name = name,
                            direction = direction,
                            kind = kind,
                            status = status,
                            bytes = obj.optLong("bytes", 0L),
                            total = obj.optLong("total", 0L),
                            speed = obj.optDouble("speed", 0.0),
                            exported = exportedFlowMap[id],
                        )
                    )
                }
            }
            if (exportedAny) {
                prefs?.edit()?.putStringSet(KEY_EXPORTED_FLOW_IDS, exportedFlowSet)?.apply()
                prefs?.let { saveExportedMap(it, KEY_EXPORTED_FLOW_MAP, exportedFlowMap) }
            }

            val clipArr = json.optJSONArray("clipboard") ?: JSONArray()
            val clipboard = buildList {
                for (i in 0 until clipArr.length()) {
                    val obj = clipArr.getJSONObject(i)
                    add(
                        FlowClipboardItem(
                            id = obj.optString("id"),
                            peerName = obj.optString("peerName", "Device"),
                            text = obj.optString("text", ""),
                            receivedAt = obj.optLong("receivedAt", 0L),
                        )
                    )
                }
            }

            _uiState.value = _uiState.value.copy(
                flowEnabled = enabled,
                flowPort = port,
                flowAddresses = addrs,
                flowPeers = peers,
                flowPairings = pairings,
                flowIncoming = incoming,
                flowTransfers = transfers,
                flowClipboard = clipboard,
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
                Triple("ARGON Flow v2", "Local encrypted sharing active", null)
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

    private fun loadExportedMap(
        sp: SharedPreferences,
        key: String,
        target: MutableMap<String, ExportedFile>,
    ) {
        val raw = sp.getString(key, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                val uriStr = obj.optString("uri").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name", "file")
                val mime = obj.optString("mime", "application/octet-stream")
                target[id] = ExportedFile(Uri.parse(uriStr), name, mime)
            }
        }
    }

    private fun saveExportedMap(
        sp: SharedPreferences,
        key: String,
        source: Map<String, ExportedFile>,
    ) {
        runCatching {
            val root = JSONObject()
            for ((id, item) in source) {
                root.put(
                    id,
                    JSONObject()
                        .put("uri", item.uri?.toString() ?: "")
                        .put("name", item.displayPath)
                        .put("mime", item.mimeType)
                )
            }
            sp.edit().putString(key, root.toString()).apply()
        }
    }
}
