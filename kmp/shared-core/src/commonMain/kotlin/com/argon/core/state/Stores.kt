package com.argon.core.state

import com.argon.core.bridge.ArgonEngineBridge
import com.argon.core.model.AppLanguage
import com.argon.core.model.AppSettings
import com.argon.core.model.AppThemeMode
import com.argon.core.model.DownloadFilter
import com.argon.core.model.DownloadStatus
import com.argon.core.model.DownloadTask
import com.argon.core.model.DownloaderSnapshot
import com.argon.core.model.FlowSnapshot
import com.argon.core.model.FlowTransfer
import com.argon.core.model.HistoryEntry
import com.argon.core.model.MainTab
import com.argon.core.model.MediaCategory
import com.argon.core.model.StatusNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DownloadsStore(
    private val bridge: ArgonEngineBridge,
) {
    val snapshot: StateFlow<DownloaderSnapshot> = bridge.downloaderSnapshot

    private val _filter = MutableStateFlow(DownloadFilter.ALL)
    val filter: StateFlow<DownloadFilter> = _filter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTaskId = MutableStateFlow<String?>(null)
    val selectedTaskId: StateFlow<String?> = _selectedTaskId.asStateFlow()

    fun setFilter(filter: DownloadFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTask(taskId: String?) {
        _selectedTaskId.value = taskId
    }

    fun filteredTasks(
        tasks: List<DownloadTask> = snapshot.value.tasks,
        filter: DownloadFilter = _filter.value,
        query: String = _searchQuery.value,
    ): List<DownloadTask> {
        val needle = query.trim().lowercase()
        return tasks.filter { task ->
            val matchesFilter = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED
                DownloadFilter.PAUSED -> task.status == DownloadStatus.PAUSED
                DownloadFilter.COMPLETED -> task.status == DownloadStatus.COMPLETED
                DownloadFilter.ERROR -> task.status == DownloadStatus.ERROR || task.status == DownloadStatus.CANCELLED
            }
            val matchesQuery = needle.isEmpty() ||
                task.filename.lowercase().contains(needle) ||
                task.url.lowercase().contains(needle)
            matchesFilter && matchesQuery
        }
    }

    suspend fun addDownload(
        url: String,
        filename: String? = null,
        segments: Int = 8,
        expectedSha256: String? = null,
        headersJson: String? = null,
    ): Result<String> = bridge.addDownload(url, filename, segments, expectedSha256, headersJson)

    suspend fun pause(id: String): Result<Unit> = bridge.pauseDownload(id)
    suspend fun resume(id: String): Result<Unit> = bridge.resumeDownload(id)
    suspend fun cancel(id: String): Result<Unit> = bridge.cancelDownload(id)
    suspend fun delete(id: String, removeFile: Boolean = false): Result<Unit> = bridge.deleteDownload(id, removeFile)
    suspend fun retry(id: String): Result<Unit> = bridge.retryDownload(id)
    suspend fun refreshUrl(id: String, newUrl: String): Result<Unit> = bridge.refreshDownloadUrl(id, newUrl)
    suspend fun clearCompleted(): Result<Int> = bridge.clearCompleted()
    suspend fun setSpeedLimit(bytesPerSec: Long): Result<Unit> = bridge.setGlobalSpeedLimit(bytesPerSec)
}

class FlowStore(
    private val bridge: ArgonEngineBridge,
) {
    val snapshot: StateFlow<FlowSnapshot> = bridge.flowSnapshot

    private val _hiddenTransferIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenTransferIds: StateFlow<Set<String>> = _hiddenTransferIds.asStateFlow()

    private val _selectedTransferIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTransferIds: StateFlow<Set<String>> = _selectedTransferIds.asStateFlow()

    fun visibleTransfers(
        transfers: List<FlowTransfer> = snapshot.value.transfers,
        hiddenIds: Set<String> = _hiddenTransferIds.value,
    ): List<FlowTransfer> = transfers.filterNot { it.id in hiddenIds }

    fun toggleTransferSelection(id: String) {
        _selectedTransferIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllVisible() {
        _selectedTransferIds.value = visibleTransfers().map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedTransferIds.value = emptySet()
    }

    fun removeSelectedTransfers() {
        val selected = _selectedTransferIds.value
        if (selected.isEmpty()) return
        _hiddenTransferIds.update { it + selected }
        _selectedTransferIds.value = emptySet()
    }

    fun clearFinishedTransfers() {
        val finishedIds = snapshot.value.transfers.filter { it.isTerminal }.map { it.id }.toSet()
        if (finishedIds.isEmpty()) return
        _hiddenTransferIds.update { it + finishedIds }
        _selectedTransferIds.update { it - finishedIds }
    }

    suspend fun setEnabled(enabled: Boolean): Result<Unit> = bridge.setFlowEnabled(enabled)
    suspend fun connectPeer(address: String): Result<Unit> = bridge.connectFlowPeer(address)
    suspend fun pairPeer(peerId: String): Result<Unit> = bridge.pairFlowPeer(peerId)
    suspend fun confirmPairing(pairingId: String, accept: Boolean): Result<Unit> = bridge.confirmFlowPairing(pairingId, accept)
    suspend fun respondIncoming(requestId: String, accept: Boolean): Result<Unit> = bridge.respondFlowIncoming(requestId, accept)
    suspend fun sendFiles(peerId: String, paths: List<String>): Result<Unit> = bridge.sendFlowFiles(peerId, paths)
    suspend fun sendText(peerId: String, text: String): Result<Unit> = bridge.sendFlowText(peerId, text)
    suspend fun cancelTransfer(transferId: String): Result<Unit> = bridge.cancelFlowTransfer(transferId)
    suspend fun revokePeer(peerId: String): Result<Unit> = bridge.revokeFlowPeer(peerId)
}

class SettingsStore(
    initial: AppSettings = AppSettings(),
) {
    private val _settings = MutableStateFlow(initial)
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
    }

    fun setLanguage(language: AppLanguage) = update { it.copy(language = language) }
    fun setThemeMode(themeMode: AppThemeMode) = update { it.copy(themeMode = themeMode) }
    fun setDeviceName(name: String) = update { it.copy(deviceName = name) }
    fun setDownloadDirectory(path: String) = update { it.copy(downloadDirectory = path) }
    fun setSpeedLimit(bytesPerSec: Long) = update { it.copy(speedLimitBytesPerSec = bytesPerSec.coerceAtLeast(0L)) }
}

class HistoryStore(
    initialEntries: List<HistoryEntry> = emptyList(),
) {
    private val _entries = MutableStateFlow(initialEntries)
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    private val _categoryFilter = MutableStateFlow(MediaCategory.ALL)
    val categoryFilter: StateFlow<MediaCategory> = _categoryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setCategoryFilter(category: MediaCategory) {
        _categoryFilter.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addEntry(entry: HistoryEntry) {
        _entries.update { current -> listOf(entry) + current.filterNot { it.id == entry.id } }
    }

    fun removeEntry(id: String) {
        _entries.update { current -> current.filterNot { it.id == id } }
    }

    fun clearAll() {
        _entries.value = emptyList()
    }

    fun filteredEntries(
        entries: List<HistoryEntry> = _entries.value,
        category: MediaCategory = _categoryFilter.value,
        query: String = _searchQuery.value,
    ): List<HistoryEntry> {
        val needle = query.trim().lowercase()
        return entries.filter { entry ->
            val matchesCat = category == MediaCategory.ALL || entry.category == category
            val matchesQuery = needle.isEmpty() ||
                entry.filename.lowercase().contains(needle) ||
                entry.url.lowercase().contains(needle)
            matchesCat && matchesQuery
        }
    }
}

class ArgonAppStore(
    val bridge: ArgonEngineBridge,
    initialSettings: AppSettings = AppSettings(),
    initialHistory: List<HistoryEntry> = emptyList(),
) {
    val downloads = DownloadsStore(bridge)
    val flow = FlowStore(bridge)
    val settings = SettingsStore(initialSettings)
    val history = HistoryStore(initialHistory)

    private val _activeTab = MutableStateFlow(MainTab.DOWNLOADS)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _commandPaletteOpen = MutableStateFlow(false)
    val commandPaletteOpen: StateFlow<Boolean> = _commandPaletteOpen.asStateFlow()

    private val _statusNotice = MutableStateFlow<StatusNotice?>(null)
    val statusNotice: StateFlow<StatusNotice?> = _statusNotice.asStateFlow()

    private var nextNoticeId = 1L

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun setCommandPaletteOpen(open: Boolean) {
        _commandPaletteOpen.value = open
    }

    fun postNotice(message: String, isError: Boolean = false) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        _statusNotice.value = StatusNotice(id = nextNoticeId++, message = trimmed, isError = isError)
    }

    fun dismissNotice() {
        _statusNotice.value = null
    }
}
