package com.argon.core.bridge

import uniffi.argon_mobile_core.ArgonMobileEngine
import uniffi.argon_mobile_core.MobileEventListener
import java.io.File

/**
 * JVM/Desktop adapter bridging UniFFI-generated [ArgonMobileEngine] to [ArgonNativeEngineAdapter].
 */
class UniffiEngineAdapter(
    stateDir: File,
    downloadDir: File,
    flowStorageDir: File,
    flowReceiveDir: File,
    deviceName: String,
    onDownloadsChanged: () -> Unit = {},
    onFlowChanged: () -> Unit = {},
) : ArgonNativeEngineAdapter {

    private val listener = object : MobileEventListener {
        override fun onDownloaderEvent(eventJson: String) = onDownloadsChanged()
        override fun onFlowEvent(eventJson: String) = onFlowChanged()
    }

    init {
        stateDir.mkdirs()
        downloadDir.mkdirs()
        flowStorageDir.mkdirs()
        flowReceiveDir.mkdirs()
    }

    private val engine = ArgonMobileEngine(
        stateDir = stateDir.absolutePath,
        downloadDir = downloadDir.absolutePath,
        flowStorageDir = flowStorageDir.absolutePath,
        flowReceiveDir = flowReceiveDir.absolutePath,
        deviceName = deviceName,
        listener = listener,
    )

    override fun downloaderSnapshotJson(): String = engine.downloaderSnapshotJson()

    override fun addDownload(
        url: String,
        filename: String?,
        segments: Int,
        expectedSha256: String?,
        headersJson: String?,
    ): String = engine.addDownloadAdvanced(
        url = url,
        filename = filename,
        segmentCount = segments.coerceIn(1, 32).toUInt(),
        expectedSha256 = expectedSha256,
        headersJson = headersJson,
    )

    override fun pauseDownload(id: String) = engine.pauseDownload(id)
    override fun resumeDownload(id: String, force: Boolean) = engine.resumeDownload(id, force)
    override fun removeDownload(id: String, deleteFile: Boolean) = engine.removeDownload(id, deleteFile)
    override fun restartDownload(id: String) = engine.restartDownload(id)
    override fun refreshDownloadUrl(id: String, newUrl: String) = engine.refreshDownloadUrl(id, newUrl)

    override fun clearCompleted(): Int {
        engine.clearCompleted()
        return 0
    }

    override fun updateSettingsJson(patchJson: String): String = engine.updateSettingsJson(patchJson)
    override fun setTaskPriority(id: String, priority: Int) = engine.dlSetTaskPriority(id, priority)

    override fun flowSnapshotJson(): String = engine.flowSnapshotJson()
    override fun flowStart() = engine.flowStart()
    override fun flowStop() = engine.flowStop()
    override fun flowConnect(address: String) = engine.flowConnect(address)
    override fun flowPairPeer(id: String) = engine.flowPairPeer(id)
    override fun flowConfirmPairing(id: String, accepted: Boolean) = engine.flowConfirmPairing(id, accepted)
    override fun flowRespondIncoming(id: String, accepted: Boolean) = engine.flowRespondIncoming(id, accepted)
    override fun flowSendFiles(peerId: String, paths: List<String>) {
        engine.flowSendFiles(peerId, paths)
    }

    override fun flowSendText(peerId: String, text: String) {
        engine.flowSendText(peerId, text)
    }

    override fun flowCancel(id: String) = engine.flowCancel(id)
    override fun flowRevoke(id: String) = engine.flowRevoke(id)
    override fun flowRemoveTransfer(id: String) = engine.flowRemoveTransfer(id)
    override fun flowClearFinished(): Int = engine.flowClearFinished().toInt()
    override fun shutdown() = engine.shutdown()

    companion object {
        /**
         * Configures JNA's `jna.library.path` so UniFFI can locate `argon_mobile_core.dll`
         * / `libargon_mobile_core.so` from Compose Desktop `appResources`, packaged `app/resources`,
         * executable directory, or dev checkout. Returns the candidate directories added.
         */
        fun configureNativeLibraryPath(): List<String> {
            val resDir = System.getProperty("compose.application.resources.dir", "")
            val appDir = System.getProperty("user.dir", "")
            val exeDir = runCatching {
                ProcessHandle.current().info().command().orElse("")
                    .takeIf { it.isNotBlank() }?.let { File(it).parentFile?.absolutePath }.orEmpty()
            }.getOrDefault("")
            val candidates = listOf(
                File(resDir),
                File(resDir, "windows-x64"),
                File(exeDir, "app/resources"),
                File(exeDir, "resources"),
                File(exeDir),
                File(appDir, "app/resources"),
                File("appResources/windows-x64"),
                File("desktopApp/appResources/windows-x64"),
                File("kmp/desktopApp/appResources/windows-x64"),
            ).filter { it.path.isNotBlank() && it.isDirectory }.map { it.absolutePath }.distinct()

            if (candidates.isNotEmpty()) {
                val existing = System.getProperty("jna.library.path").orEmpty()
                val joined = (candidates + existing.split(File.pathSeparator).filter { it.isNotBlank() })
                    .distinct()
                    .joinToString(File.pathSeparator)
                System.setProperty("jna.library.path", joined)
            }
            return candidates
        }
    }
}
