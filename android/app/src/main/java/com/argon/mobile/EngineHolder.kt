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
import com.argon.mobile.storage.MediaMuxerHelper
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import uniffi.argon_mobile_core.ArgonMobileEngine
import uniffi.argon_mobile_core.MobileEventListener
import java.io.File
import java.util.Locale

data class DownloadItem(
    val id: String,
    val filename: String,
    val url: String,
    val originalUrl: String = "",
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Double,
    val etaSeconds: Long = 0L,
    val errorMessage: String? = null,
    val category: String = "other",
    val resumeNotice: String? = null,
    val chunksCount: Int = 0,
    val completedChunks: Int = 0,
    val checksumExpected: String? = null,
    val checksumActual: String? = null,
    val checksumVerified: Boolean? = null,
    val mediaTitle: String? = null,
    val mediaQuality: String? = null,
    val isAudioOnly: Boolean = false,
    val exported: ExportedFile? = null,
)

data class MediaFormatItem(
    val id: String,
    val ext: String,
    val resolution: String,
    val fps: Int?,
    val filesize: Long?,
    val vcodec: String,
    val acodec: String,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val label: String,
)

data class MediaProbeResult(
    val url: String,
    val platform: String,
    val title: String,
    val uploader: String?,
    val thumbnail: String?,
    val duration: Double?,
    val formats: List<MediaFormatItem>,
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
    val proxyMode: String = "system",
    val proxyUrl: String = "",
    val realDebridApiKey: String = "",
)

data class EngineUiState(
    val initialized: Boolean = false,
    val appVersion: String = "3.4.8",
    val lang: AppLang = AppLang.AR,
    val isDarkTheme: Boolean = true,
    val error: String? = null,
    val infoMessage: String? = null,
    val downloads: List<DownloadItem> = emptyList(),
    val probingMedia: Boolean = false,
    val mediaProbe: MediaProbeResult? = null,
    val mediaProbeError: String? = null,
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
    private const val KEY_DARK_THEME = "app_dark_theme"
    private const val KEY_CUSTOM_FOLDER = "custom_folder_uri"
    private const val KEY_EXPORTED_IDS = "exported_ids"
    private const val KEY_EXPORTED_FLOW_IDS = "exported_flow_ids"
    private const val KEY_EXPORTED_DOWNLOAD_MAP = "exported_download_map"
    private const val KEY_EXPORTED_FLOW_MAP = "exported_flow_map"
    private const val KEY_DISMISSED_FLOW_IDS = "dismissed_flow_ids"
    private const val KEY_PENDING_MUX_JOBS = "pending_mux_jobs"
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
    private val seenDiscoveredAddrs = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val probeSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val activeMuxingIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val failedExportIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val dismissedFlowIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val activeFlowStagingFiles = java.util.concurrent.CopyOnWriteArrayList<String>()

    private data class PendingMuxJob(
        val videoTaskId: String,
        val audioTaskId: String,
        val outputFilename: String,
    )
    private val pendingMuxJobs = java.util.concurrent.ConcurrentHashMap<String, PendingMuxJob>()
    private val muxHelperAudioIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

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
        sp.getStringSet(KEY_DISMISSED_FLOW_IDS, emptySet())?.let { dismissedFlowIds.addAll(it) }
        loadPendingMuxJobs(sp)

        val wifiOnly = sp.getBoolean(KEY_WIFI_ONLY, false)
        val lang = if (sp.getString(KEY_LANG, "AR") == "EN") AppLang.EN else AppLang.AR
        val isDark = sp.getBoolean(KEY_DARK_THEME, true)
        val customFolder = sp.getString(KEY_CUSTOM_FOLDER, null)?.let { Uri.parse(it) }
        val deviceName = Build.MODEL ?: "Android"
        val currentVersion = runCatching {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "3.2.0"
        }.getOrDefault("3.2.0")

        _uiState.update {
            it.copy(
                appVersion = currentVersion,
                wifiOnly = wifiOnly,
                lang = lang,
                isDarkTheme = isDark,
                customFolderUri = customFolder,
                deviceName = deviceName,
            )
        }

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

    @Volatile
    private var lastSnapshotRefreshMs = 0L

    override fun onDownloaderEvent(eventJson: String) {
        val now = System.currentTimeMillis()
        val isProgressOnly = eventJson.contains("\"progress\"", ignoreCase = true)
        if (isProgressOnly && now - lastSnapshotRefreshMs < 200L) {
            return
        }
        lastSnapshotRefreshMs = now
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

    fun setDarkTheme(dark: Boolean) {
        prefs?.edit()?.putBoolean(KEY_DARK_THEME, dark)?.apply()
        _uiState.value = _uiState.value.copy(isDarkTheme = dark)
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
        val cleaned = msg.trim()
        if (cleaned.isEmpty() || cleaned == "✓") return
        _uiState.value = _uiState.value.copy(infoMessage = cleaned)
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
        mediaInfoJson: String? = null,
        mirrors: List<String>? = null,
    ) {
        if (!checkWifiAllowed()) return
        val eng = engine
        if (eng == null) {
            val msg = if (_uiState.value.lang == AppLang.AR) {
                "جاري التشغيل، حاول بعد لحظة"
            } else {
                "Starting, please wait"
            }
            _uiState.value = _uiState.value.copy(error = msg)
            return
        }
        val trimmedUrl = url.trim()
        if (!isSupportedDownloadUrl(trimmedUrl)) {
            val msg = if (_uiState.value.lang == AppLang.AR) {
                "رابط غير مدعوم. يُسمح فقط بروابط http/https أو magnet."
            } else {
                "Unsupported URL scheme. Only http/https and magnet links are allowed."
            }
            _uiState.update { it.copy(error = msg) }
            return
        }
        if (trimmedUrl.startsWith("magnet:", ignoreCase = true) && _uiState.value.engineSettings.realDebridApiKey.isBlank()) {
            val msg = if (_uiState.value.lang == AppLang.AR) {
                "روابط Magnet على Android تتطلب مفتاح Real-Debrid (الإعدادات ← إعدادات متقدمة)."
            } else {
                "Magnet links on Android require a Real-Debrid API key (Settings → Advanced Settings)."
            }
            _uiState.value = _uiState.value.copy(error = msg)
            return
        }
        scope.launch {
            try {
                eng.addDownloadWithMedia(
                    url = url.trim(),
                    filename = filename?.takeIf { it.isNotBlank() },
                    segmentCount = segmentCount?.toUInt(),
                    expectedSha256 = expectedSha256?.takeIf { it.isNotBlank() },
                    headersJson = headersJson?.takeIf { it.isNotBlank() },
                    mediaInfoJson = mediaInfoJson?.takeIf { it.isNotBlank() },
                    mirrors = mirrors?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() },
                )
                _uiState.value = _uiState.value.copy(mediaProbe = null, mediaProbeError = null)
                refreshDownloaderSnapshot()
                syncForegroundService()
            } catch (t: Throwable) {
                Log.e(TAG, "addDownload failed", t)
                _uiState.value = _uiState.value.copy(error = t.message ?: "Download failed to start")
            }
        }
    }

    fun addHdMuxedDownload(
        url: String,
        probe: MediaProbeResult,
        videoFormat: MediaFormatItem,
        audioFormat: MediaFormatItem,
    ) {
        if (!checkWifiAllowed()) return
        val eng = engine
        if (eng == null) {
            _uiState.value = _uiState.value.copy(
                error = if (_uiState.value.lang == AppLang.AR) "المحرك قيد التشغيل، حاول بعد لحظة" else "Engine is still starting, please wait"
            )
            return
        }
        scope.launch {
            try {
                val safeTitle = probe.title
                    .replace(Regex("""[\\/:*?"<>|]"""), "_")
                    .trim()
                    .ifBlank { "argon_video" }
                    .take(120)

                val videoMeta = JSONObject().apply {
                    put("title", probe.title)
                    probe.uploader?.let { put("author", it) }
                    put("platform", probe.platform)
                    put("quality", videoFormat.resolution)
                    put("isAudioOnly", false)
                    put("selectedFormatId", videoFormat.id)
                }.toString()

                val audioMeta = JSONObject().apply {
                    put("title", probe.title)
                    probe.uploader?.let { put("author", it) }
                    put("platform", probe.platform)
                    put("quality", "Audio")
                    put("isAudioOnly", true)
                    put("selectedFormatId", audioFormat.id)
                }.toString()

                val videoJson = JSONObject(
                    eng.addDownloadWithMedia(
                        url = url.trim(),
                        filename = "${safeTitle}_video.${videoFormat.ext}",
                        segmentCount = null,
                        expectedSha256 = null,
                        headersJson = null,
                        mediaInfoJson = videoMeta,
                        mirrors = null,
                    )
                )
                val audioJson = JSONObject(
                    eng.addDownloadWithMedia(
                        url = url.trim(),
                        filename = "${safeTitle}_audio.${audioFormat.ext}",
                        segmentCount = null,
                        expectedSha256 = null,
                        headersJson = null,
                        mediaInfoJson = audioMeta,
                        mirrors = null,
                    )
                )
                val videoId = videoJson.optString("id")
                val audioId = audioJson.optString("id")
                if (videoId.isNotBlank() && audioId.isNotBlank()) {
                    pendingMuxJobs[videoId] = PendingMuxJob(videoId, audioId, "$safeTitle.mp4")
                    muxHelperAudioIds.add(audioId)
                    savePendingMuxJobs()
                }
                _uiState.value = _uiState.value.copy(mediaProbe = null, mediaProbeError = null)
                refreshDownloaderSnapshot()
                syncForegroundService()
            } catch (t: Throwable) {
                Log.e(TAG, "addHdMuxedDownload failed", t)
                _uiState.value = _uiState.value.copy(error = t.message ?: "HD download failed to start")
            }
        }
    }

    fun detectPlatform(url: String): String {
        val eng = engine ?: return "other"
        return runCatching { eng.detectUrlPlatform(url.trim()) }.getOrDefault("other")
    }

    fun clearMediaProbe() {
        _uiState.value = _uiState.value.copy(
            probingMedia = false,
            mediaProbe = null,
            mediaProbeError = null,
        )
    }

    fun probeMedia(rawUrl: String) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        val eng = engine
        if (eng == null) {
            _uiState.value = _uiState.value.copy(error = "Engine is still starting")
            return
        }
        val seq = probeSeq.incrementAndGet()
        _uiState.value = _uiState.value.copy(
            probingMedia = true,
            mediaProbe = null,
            mediaProbeError = null,
        )
        scope.launch {
            runCatching {
                val json = JSONObject(eng.probeMedia(url))
                val formatsArr = json.optJSONArray("formats") ?: JSONArray()
                val formats = buildList {
                    for (i in 0 until formatsArr.length()) {
                        val f = formatsArr.getJSONObject(i)
                        add(
                            MediaFormatItem(
                                id = f.optString("id"),
                                ext = f.optString("ext", "mp4"),
                                resolution = f.optString("resolution", "HD"),
                                fps = if (f.has("fps") && !f.isNull("fps")) f.optInt("fps") else null,
                                filesize = if (f.has("filesize") && !f.isNull("filesize")) f.optLong("filesize") else null,
                                vcodec = f.optString("vcodec", "none"),
                                acodec = f.optString("acodec", "none"),
                                hasVideo = f.optBoolean("hasVideo", false),
                                hasAudio = f.optBoolean("hasAudio", false),
                                label = f.optString("label", f.optString("resolution", "Format")),
                            )
                        )
                    }
                }
                MediaProbeResult(
                    url = url,
                    platform = json.optString("platform", "other"),
                    title = json.optString("title", "Media"),
                    uploader = json.optString("uploader").takeIf { it.isNotBlank() && it != "null" },
                    thumbnail = json.optString("thumbnail").takeIf { it.isNotBlank() && it != "null" },
                    duration = if (json.has("duration") && !json.isNull("duration")) json.optDouble("duration") else null,
                    formats = formats,
                )
            }.onSuccess { result ->
                if (seq != probeSeq.get()) return@onSuccess
                _uiState.value = _uiState.value.copy(
                    probingMedia = false,
                    mediaProbe = result,
                    mediaProbeError = null,
                )
            }.onFailure { err ->
                if (seq != probeSeq.get()) return@onFailure
                Log.w(TAG, "probeMedia failed for $url: ${err.message}")
                _uiState.value = _uiState.value.copy(
                    probingMedia = false,
                    mediaProbe = null,
                    mediaProbeError = err.message ?: "Probe failed",
                )
            }
        }
    }

    fun restartDownload(id: String) {
        if (!checkWifiAllowed()) return
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.restartDownload(id) }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    fun refreshDownloadUrl(id: String, newUrl: String) {
        val trimmed = newUrl.trim()
        if (trimmed.isBlank()) return
        if (!isSupportedDownloadUrl(trimmed)) {
            _uiState.update {
                it.copy(
                    error = if (it.lang == AppLang.AR) {
                        "رابط غير مدعوم. يُسمح فقط بروابط http/https أو magnet."
                    } else {
                        "Unsupported URL scheme. Only http/https and magnet links are allowed."
                    }
                )
            }
            return
        }
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.refreshDownloadUrl(id, trimmed) }
                .onFailure { err -> _uiState.update { it.copy(error = err.message) } }
            refreshDownloaderSnapshot()
            syncForegroundService()
        }
    }

    private fun isSupportedDownloadUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("magnet:?")
    }

    fun verifyDownloadHash(id: String) {
        val eng = engine ?: return
        scope.launch {
            runCatching { eng.verifyDownloadHash(id) }
                .onSuccess { hash ->
                    if (!hash.isNullOrBlank()) {
                        _uiState.value = _uiState.value.copy(infoMessage = "SHA-256: $hash")
                    }
                    refreshDownloaderSnapshot()
                }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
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

    fun dismissFlowTransfer(transferId: String) {
        dismissFlowTransfers(listOf(transferId))
    }

    fun dismissFlowTransfers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        dismissedFlowIds.addAll(ids)
        val trimmed = dismissedFlowIds.toList().takeLast(200)
        prefs?.edit()?.putStringSet(KEY_DISMISSED_FLOW_IDS, trimmed.toSet())?.apply()
        val idSet = ids.toSet()
        _uiState.update { state ->
            state.copy(flowTransfers = state.flowTransfers.filterNot { it.id in idSet })
        }
    }

    fun clearCompletedDownloads() {
        val eng = engine ?: return
        val cleanableFlow = _uiState.value.flowTransfers
            .filter {
                it.status.equals("completed", true) ||
                    it.status.equals("error", true) ||
                    it.status.equals("failed", true) ||
                    it.status.equals("cancelled", true) ||
                    it.status.equals("canceled", true)
            }
            .map { it.id }
        if (cleanableFlow.isNotEmpty()) {
            dismissFlowTransfers(cleanableFlow)
        }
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
                }
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
        }
    }

    fun updateNetworkSettings(proxyMode: String, proxyUrl: String, realDebridApiKey: String) {
        val eng = engine ?: return
        scope.launch {
            val patch = JSONObject().apply {
                put("proxyMode", proxyMode.trim().lowercase())
                put("proxyUrl", proxyUrl.trim())
                put("realDebridApiKey", realDebridApiKey.trim())
            }
            runCatching { eng.updateSettingsJson(patch.toString()) }
                .onSuccess {
                    refreshEngineSettings()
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
            activeFlowStagingFiles.addAll(paths)
            try {
                eng.flowSendFiles(peerId, paths)
                _uiState.value = _uiState.value.copy(pendingSharedFiles = emptyList())
            } catch (t: Throwable) {
                activeFlowStagingFiles.removeAll(paths.toSet())
                paths.forEach { runCatching { File(it).delete() } }
                _uiState.value = _uiState.value.copy(error = t.message)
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

    fun onNetworkRestored() {
        if (!checkWifiAllowed()) return
        refreshSnapshots()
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
                    proxyMode = json.optString("proxyMode", "system"),
                    proxyUrl = json.optString("proxyUrl", ""),
                    realDebridApiKey = json.optString("realDebridApiKey", ""),
                )
            )
        }.onFailure { Log.e(TAG, "refreshEngineSettings failed", it) }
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

            // First check if any pending HD mux jobs have both tracks completed
            if (pendingMuxJobs.isNotEmpty() && ctx != null) {
                val statusById = HashMap<String, String>(tasksArr.length())
                for (i in 0 until tasksArr.length()) {
                    val o = tasksArr.getJSONObject(i)
                    statusById[o.optString("id")] = o.optString("status", "")
                }
                for ((videoId, job) in pendingMuxJobs.entries.toList()) {
                    val vStatus = statusById[job.videoTaskId] ?: ""
                    val aStatus = statusById[job.audioTaskId] ?: ""
                    if (vStatus.equals("completed", ignoreCase = true) &&
                        aStatus.equals("completed", ignoreCase = true)
                    ) {
                        if (!activeMuxingIds.add(videoId)) continue
                        scope.launch {
                            try {
                                val vFile = File(eng.completedDownloadPath(job.videoTaskId))
                                val aFile = File(eng.completedDownloadPath(job.audioTaskId))
                                val muxDir = File(ctx.cacheDir, "mux_staging").apply { mkdirs() }
                                val outFile = File(muxDir, job.outputFilename)
                                MediaMuxerHelper.muxVideoAndAudio(vFile, aFile, outFile).onSuccess { muxed ->
                                    var exportedOk = false
                                    synchronized(exportLock) {
                                        MediaStoreExporter.exportFile(ctx, muxed, job.outputFilename, customTree)
                                            .onSuccess { exported ->
                                                exportedOk = true
                                                val latestSet = prefs?.getStringSet(KEY_EXPORTED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
                                                latestSet.add(job.videoTaskId)
                                                exportedDownloadMap[job.videoTaskId] = exported
                                                prefs?.edit()?.putStringSet(KEY_EXPORTED_IDS, latestSet)?.apply()
                                                prefs?.let { sp ->
                                                    saveExportedMap(sp, KEY_EXPORTED_DOWNLOAD_MAP, exportedDownloadMap)
                                                }
                                            }
                                            .onFailure { exportErr ->
                                                Log.e(TAG, "Mux export failed; keeping muxed file intact: ${exportErr.message}")
                                                _uiState.value = _uiState.value.copy(error = exportErr.message)
                                            }
                                    }
                                    if (exportedOk) {
                                        pendingMuxJobs.remove(videoId)
                                        muxHelperAudioIds.remove(job.audioTaskId)
                                        savePendingMuxJobs()
                                        runCatching { muxed.delete() }
                                        runCatching { vFile.delete() }
                                        runCatching { aFile.delete() }
                                        runCatching { eng.removeDownload(job.audioTaskId, true) }
                                    }
                                }.onFailure { err ->
                                    Log.w(TAG, "MediaMuxer failed: ${err.message}")
                                    pendingMuxJobs.remove(videoId)
                                    muxHelperAudioIds.remove(job.audioTaskId)
                                    savePendingMuxJobs()
                                    runCatching { outFile.delete() }
                                    runCatching { aFile.delete() }
                                    runCatching { eng.removeDownload(job.audioTaskId, true) }
                                }
                            } finally {
                                activeMuxingIds.remove(videoId)
                                refreshDownloaderSnapshot()
                            }
                        }
                    } else if (vStatus.equals("error", ignoreCase = true) || aStatus.equals("error", ignoreCase = true)) {
                        pendingMuxJobs.remove(videoId)
                        muxHelperAudioIds.remove(job.audioTaskId)
                        savePendingMuxJobs()
                        runCatching { eng.removeDownload(job.audioTaskId, true) }
                    }
                }
            }

            val items = buildList {
                for (i in 0 until tasksArr.length()) {
                    val obj = tasksArr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id in muxHelperAudioIds) continue
                    val filename = obj.optString("filename", "file")
                    val status = obj.optString("status", "unknown")

                    if (status.equals("Completed", ignoreCase = true) && ctx != null && !pendingMuxJobs.containsKey(id)) {
                        synchronized(exportLock) {
                            if (id !in exportedSet || exportedDownloadMap[id] == null) {
                                runCatching {
                                    val stagingPath = eng.completedDownloadPath(id)
                                    val stagingFile = File(stagingPath)
                                    if (stagingFile.exists()) {
                                        MediaStoreExporter.exportFile(ctx, stagingFile, filename, customTree)
                                            .onSuccess { exported ->
                                                exportedSet.add(id)
                                                failedExportIds.remove(id)
                                                exportedDownloadMap[id] = exported
                                                exportedAny = true
                                                // Reclaim internal staging space now that the file is safely exported
                                                runCatching { stagingFile.delete() }
                                            }
                                            .onFailure { exportErr ->
                                                Log.e(TAG, "Export failed for download $id ($filename)", exportErr)
                                                if (failedExportIds.add(id)) {
                                                    _uiState.update {
                                                        it.copy(error = exportErr.message ?: "Failed to save $filename")
                                                    }
                                                }
                                            }
                                    }
                                }
                            }
                        }
                    }

                    val chunksArr = obj.optJSONArray("chunks")
                    val chunksCount = chunksArr?.length() ?: 0
                    var completedChunks = 0
                    if (chunksArr != null) {
                        for (c in 0 until chunksArr.length()) {
                            if (chunksArr.optJSONObject(c)?.optString("status") == "completed") {
                                completedChunks++
                            }
                        }
                    }
                    val checksumObj = obj.optJSONObject("checksum")
                    val mediaObj = obj.optJSONObject("mediaInfo")
                    val errorMsg = obj.optString("errorMessage").takeIf { it.isNotBlank() && it != "null" }

                    add(
                        DownloadItem(
                            id = id,
                            filename = filename,
                            url = obj.optString("url"),
                            originalUrl = obj.optString("originalUrl", obj.optString("url")),
                            status = status,
                            downloadedBytes = obj.optLong("downloadedBytes", 0L),
                            totalBytes = obj.optLong("totalBytes", 0L),
                            speedBytesPerSec = obj.optDouble("speedBytesPerSec", 0.0),
                            etaSeconds = obj.optLong("etaSeconds", 0L),
                            errorMessage = errorMsg,
                            category = obj.optString("category", "other"),
                            resumeNotice = obj.optString("resumeNotice").takeIf { it.isNotBlank() && it != "null" },
                            chunksCount = chunksCount,
                            completedChunks = completedChunks,
                            checksumExpected = checksumObj?.optString("expected")?.takeIf { it.isNotBlank() && it != "null" },
                            checksumActual = checksumObj?.optString("actual")?.takeIf { it.isNotBlank() && it != "null" },
                            checksumVerified = if (checksumObj != null && checksumObj.has("verified") && !checksumObj.isNull("verified")) {
                                checksumObj.optBoolean("verified")
                            } else null,
                            mediaTitle = mediaObj?.optString("title")?.takeIf { it.isNotBlank() && it != "null" },
                            mediaQuality = mediaObj?.optString("quality")?.takeIf { it.isNotBlank() && it != "null" },
                            isAudioOnly = mediaObj?.optBoolean("isAudioOnly", false) == true,
                            exported = exportedDownloadMap[id],
                        )
                    )
                }
            }
            if (exportedAny) {
                prefs?.edit()?.putStringSet(KEY_EXPORTED_IDS, exportedSet)?.apply()
                prefs?.let { saveExportedMap(it, KEY_EXPORTED_DOWNLOAD_MAP, exportedDownloadMap) }
            }
            _uiState.update { it.copy(downloads = items) }
        }.onFailure { Log.e(TAG, "refreshDownloaderSnapshot failed", it) }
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
                                            failedExportIds.remove("flow:$id")
                                            exportedFlowMap[id] = exported
                                            exportedAny = true
                                            runCatching { srcFile.delete() }
                                        }
                                        .onFailure { exportErr ->
                                            Log.e(TAG, "Flow export failed for $id ($name)", exportErr)
                                            if (failedExportIds.add("flow:$id")) {
                                                _uiState.update {
                                                    it.copy(error = exportErr.message ?: "Failed to save $name")
                                                }
                                            }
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

            _uiState.update {
                it.copy(
                    flowEnabled = enabled,
                    flowPort = port,
                    flowAddresses = addrs,
                    flowPeers = peers,
                    flowPairings = pairings,
                    flowIncoming = incoming,
                    flowTransfers = transfers.filterNot { it.id in dismissedFlowIds },
                    flowClipboard = clipboard,
                )
            }
        }
    }

    private fun syncForegroundService() {
        val ctx = appContext ?: return
        if (engine == null) return
        val state = _uiState.value
        val activeDownloads = state.downloads.filter {
            it.status.equals("Downloading", ignoreCase = true)
        }
        val hasActiveDownloads = activeDownloads.isNotEmpty()
        val hasActiveFlowTransfer = state.flowTransfers.any {
            it.status == "active" || it.status == "pending"
        }
        if (!hasActiveFlowTransfer && activeFlowStagingFiles.isNotEmpty()) {
            val toDelete = activeFlowStagingFiles.toList()
            activeFlowStagingFiles.clear()
            toDelete.forEach { runCatching { File(it).delete() } }
        }

        if (hasActiveDownloads || state.flowEnabled || hasActiveFlowTransfer) {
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
            ArgonTransferService.startOrUpdate(
                context = ctx,
                title = title,
                text = text,
                progress = progress,
                activeTransfer = hasActiveDownloads || hasActiveFlowTransfer
            )
        } else {
            ArgonTransferService.stop(ctx)
        }
    }

    private fun formatRate(bytesPerSec: Double): String {
        if (bytesPerSec <= 0.0) return "0 B/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB/s", kb)
        return String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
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

    private fun loadPendingMuxJobs(sp: SharedPreferences) {
        val raw = sp.getString(KEY_PENDING_MUX_JOBS, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val vId = obj.optString("videoTaskId")
                val aId = obj.optString("audioTaskId")
                val out = obj.optString("outputFilename")
                if (vId.isNotBlank() && aId.isNotBlank() && out.isNotBlank()) {
                    pendingMuxJobs[vId] = PendingMuxJob(vId, aId, out)
                    muxHelperAudioIds.add(aId)
                }
            }
        }
    }

    private fun savePendingMuxJobs() {
        val sp = prefs ?: return
        runCatching {
            val arr = JSONArray()
            for (job in pendingMuxJobs.values) {
                arr.put(
                    JSONObject()
                        .put("videoTaskId", job.videoTaskId)
                        .put("audioTaskId", job.audioTaskId)
                        .put("outputFilename", job.outputFilename)
                )
            }
            sp.edit().putString(KEY_PENDING_MUX_JOBS, arr.toString()).apply()
        }
    }
}
