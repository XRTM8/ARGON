package com.argon.desktop

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Prevents multiple ARGON desktop instances from running simultaneously.
 *
 * Uses an OS-level [FileLock] paired with a loopback-only handoff socket so
 * a second invocation can forward CLI arguments (e.g., deep links or URLs)
 * to the running instance and bring its window to the foreground.
 */
class SingleInstance(
    private val appDataDir: Path = DesktopPlatformAdapter.appDataDir(),
    private val handoffPort: Int = DEFAULT_HANDOFF_PORT,
    private val onSecondInstance: (List<String>) -> Unit = {}
) : AutoCloseable {

    private var lockFileChannel: FileChannel? = null
    private var fileLock: FileLock? = null
    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)

    /**
     * Attempts to acquire the primary instance lock.
     *
     * @return `true` if this process is the primary instance, `false` if another
     * instance is already active (and [args] have been forwarded when possible).
     */
    fun tryAcquire(args: List<String> = emptyList()): Boolean {
        Files.createDirectories(appDataDir)
        val lockPath = appDataDir.resolve("argon.instance.lock")
        val raf = RandomAccessFile(lockPath.toFile(), "rw")
        val channel = raf.channel
        val acquired = try {
            channel.tryLock()
        } catch (_: Exception) {
            null
        }

        if (acquired == null) {
            try {
                channel.close()
                raf.close()
            } catch (_: Exception) {
                // Ignore close failures on secondary instance
            }
            forwardArgsToPrimary(args)
            return false
        }

        lockFileChannel = channel
        fileLock = acquired
        startHandoffListener()
        return true
    }

    private fun startHandoffListener() {
        val server = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), handoffPort), 8)
            }
        } catch (_: Exception) {
            return
        }
        serverSocket = server
        running.set(true)

        thread(name = "argon-single-instance", isDaemon = true) {
            while (running.get()) {
                val client = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                client.use { socket ->
                    socket.soTimeout = 1500
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                    val lines = mutableListOf<String>()
                    while (lines.size < 64) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        lines.add(line)
                    }
                    try {
                        onSecondInstance(lines)
                    } catch (_: Exception) {
                        // Never crash listener thread
                    }
                }
            }
        }
    }

    private fun forwardArgsToPrimary(args: List<String>) {
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(InetAddress.getByName("127.0.0.1"), handoffPort), 1000)
                socket.soTimeout = 1000
                val payload = buildString {
                    if (args.isEmpty()) {
                        append("--focus\n")
                    } else {
                        args.take(64).forEach { arg ->
                            append(arg.replace("\r", "").replace("\n", "")).append('\n')
                        }
                    }
                    append('\n')
                }
                socket.getOutputStream().write(payload.toByteArray(StandardCharsets.UTF_8))
                socket.getOutputStream().flush()
            }
        } catch (_: Exception) {
            // Best-effort handoff
        }
    }

    override fun close() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: Exception) {
            // Ignore
        }
        serverSocket = null
        try {
            fileLock?.release()
        } catch (_: Exception) {
            // Ignore
        }
        fileLock = null
        try {
            lockFileChannel?.close()
        } catch (_: Exception) {
            // Ignore
        }
        lockFileChannel = null
    }

    companion object {
        const val DEFAULT_HANDOFF_PORT = 41524
    }
}
