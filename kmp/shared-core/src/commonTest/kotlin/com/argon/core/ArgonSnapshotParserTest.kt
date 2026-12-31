package com.argon.core

import com.argon.core.bridge.ArgonSnapshotParser
import com.argon.core.model.DownloadStatus
import com.argon.core.model.FlowTransferDirection
import com.argon.core.model.FlowTransferKind
import com.argon.core.model.FlowTransferStatus
import com.argon.core.model.MediaCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArgonSnapshotParserTest {

    @Test
    fun parsesDownloaderSnapshotCamelCase() {
        val raw = """
            {
              "tasks": [
                {
                  "id": "t1",
                  "url": "https://example.com/archive.zip",
                  "originalUrl": "https://example.com/archive.zip",
                  "filename": "archive.zip",
                  "totalBytes": 1000,
                  "downloadedBytes": 400,
                  "status": "downloading",
                  "speedBytesPerSec": 102400.0,
                  "etaSeconds": 6,
                  "category": "archive",
                  "chunks": [{"completed": true}, {"completed": false}],
                  "checksum": {"expected": "abc", "verified": false}
                }
              ],
              "stats": {
                "activeCount": 1,
                "queuedCount": 0,
                "completedCount": 0,
                "totalBytesDownloaded": 400,
                "currentTotalSpeed": 102400.0,
                "speedLimitBytesPerSec": 2097152
              }
            }
        """.trimIndent()

        val snap = ArgonSnapshotParser.parseDownloaderSnapshot(raw)
        assertEquals(1, snap.tasks.size)
        val task = snap.tasks.first()
        assertEquals("t1", task.id)
        assertEquals(DownloadStatus.DOWNLOADING, task.status)
        assertEquals(MediaCategory.ARCHIVE, task.category)
        assertEquals(2, task.chunksCount)
        assertEquals(1, task.completedChunks)
        assertEquals("abc", task.checksumExpected)
        assertEquals(2097152L, snap.globalSpeedLimitBytesPerSec)
    }

    @Test
    fun parsesFlowSnapshotSafely() {
        val raw = """
            {
              "enabled": true,
              "name": "XRTM8",
              "port": 54127,
              "addresses": ["192.168.1.5"],
              "peers": [
                {"id": "p1", "name": "Phone", "address": "192.168.1.9:54127", "trusted": true, "online": true}
              ],
              "transfers": [
                {"id": "f1", "peerName": "Phone", "name": "photo.png", "direction": "send", "kind": "file", "status": "completed", "bytes": 50, "total": 50, "speed": 0}
              ]
            }
        """.trimIndent()

        val snap = ArgonSnapshotParser.parseFlowSnapshot(raw)
        assertTrue(snap.enabled)
        assertEquals("XRTM8", snap.deviceName)
        assertEquals("192.168.1.5:54127", snap.listenAddress)
        assertEquals(1, snap.peers.size)
        assertEquals("Phone", snap.peers.first().name)
        assertEquals(FlowTransferDirection.SEND, snap.transfers.first().direction)
        assertEquals(FlowTransferKind.FILE, snap.transfers.first().kind)
        assertEquals(FlowTransferStatus.COMPLETED, snap.transfers.first().status)
    }
}
