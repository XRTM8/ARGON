package com.argon.desktop

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Serializable
data class BrowserDownloadPayload(
    val url: String,
    val filename: String? = null,
    val headers: Map<String, String>? = null,
    val method: String? = null,
    val postBody: String? = null,
    val requestId: String? = null,
    val streamKind: String? = null,
    val referer: String? = null
)

@Serializable
data class BridgeAddResult(
    val taskId: String,
    val awaitingBrowserCommit: Boolean = false
)

@Serializable
private data class PingResponse(
    val status: String = "ok",
    val app: String = "ARGON",
    val version: String,
    val capabilities: List<String>,
    val authRequired: Boolean = true,
    val authenticated: Boolean
)

@Serializable
private data class ErrorResponse(
    val error: String,
    val message: String? = null
)

@Serializable
private data class AddResponse(
    val status: String,
    val taskId: String? = null
)

interface BrowserBridgeHandler {
    fun hasFfmpeg(): Boolean = false
    fun isUpdating(): Boolean = false
    fun onAddDownload(payload: BrowserDownloadPayload): Result<BridgeAddResult>
    fun onHandoff(requestId: String, action: String): Result<BridgeAddResult?>
}

/**
 * Local loopback HTTP bridge compatible with `browser-extension/`.
 *
 * Uses JDK's built-in [HttpServer] bound strictly to `127.0.0.1`.
 * Matches the endpoint contract, headers, CORS rules, Host DNS-rebinding check,
 * and constant-time bearer token verification from `src-tauri/src/lib.rs`.
 */
class BrowserBridgeServer(
    private val expectedToken: () -> String,
    private val handler: BrowserBridgeHandler,
    private val port: Int = DEFAULT_PORT,
    private val appVersion: String = "4.0.0"
) : AutoCloseable {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private var server: HttpServer? = null
    private val running = AtomicBoolean(false)

    val boundPort: Int
        get() = server?.address?.port ?: port

    val isRunning: Boolean
        get() = running.get()

    fun start(): Int {
        if (running.get()) return boundPort
        val bindAddress = InetSocketAddress(InetAddress.getByName("127.0.0.1"), port)
        val httpServer = HttpServer.create(bindAddress, 16)
        httpServer.executor = Executors.newFixedThreadPool(8) { r ->
            Thread(r, "argon-browser-bridge").apply { isDaemon = true }
        }
        httpServer.createContext("/") { exchange ->
            try {
                handleExchange(exchange)
            } catch (_: Exception) {
                runCatching { sendJson(exchange, 500, ErrorResponse("internal_error", "Bridge error")) }
            } finally {
                exchange.close()
            }
        }
        httpServer.start()
        server = httpServer
        running.set(true)
        return httpServer.address.port
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        server?.stop(0)
        server = null
    }

    override fun close() {
        stop()
    }

    private fun handleExchange(exchange: HttpExchange) {
        val headers = exchange.requestHeaders
        val actualPort = boundPort

        val hostHeader = headers.getFirst("Host")?.trim()?.lowercase()
        if (hostHeader != null && !isAllowedHost(hostHeader, actualPort)) {
            sendJson(
                exchange,
                403,
                ErrorResponse("forbidden_host", "Invalid Host header for loopback bridge")
            )
            return
        }

        val originHeader = headers.getFirst("Origin")?.trim()
        if (originHeader != null && !isExtensionOrigin(originHeader)) {
            sendJson(
                exchange,
                403,
                ErrorResponse(
                    "forbidden_origin",
                    "Non-extension origins are blocked from communicating with ARGON loopback bridge"
                )
            )
            return
        }

        val method = exchange.requestMethod.uppercase()
        val path = exchange.requestURI.rawPath ?: "/"

        if (method == "OPTIONS") {
            if (originHeader == null || !isExtensionOrigin(originHeader)) {
                exchange.sendResponseHeaders(403, -1)
                return
            }
            exchange.responseHeaders.apply {
                set("Access-Control-Allow-Origin", originHeader)
                set("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
                set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Otium-Client, X-Argon-Token")
                set("Access-Control-Max-Age", "86400")
            }
            exchange.sendResponseHeaders(204, -1)
            return
        }

        val corsOrigin = originHeader?.takeIf { isExtensionOrigin(it) }
        if (corsOrigin != null) {
            exchange.responseHeaders.set("Access-Control-Allow-Origin", corsOrigin)
        }

        if (handler.isUpdating()) {
            exchange.sendResponseHeaders(503, -1)
            return
        }

        val tokenValid = verifyToken(
            authHeader = headers.getFirst("Authorization"),
            altHeader = headers.getFirst("X-Argon-Token"),
            expected = expectedToken()
        )

        if (method == "GET" && path == "/sample.txt") {
            if (!tokenValid) {
                sendJson(exchange, 401, ErrorResponse("unauthorized_client", "Unauthorized client"))
                return
            }
            val bodyBytes = "ARGON browser integration test.\r\n".toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.apply {
                set("Content-Type", "text/plain")
                set("Content-Disposition", "attachment; filename=argon-browser-test.txt")
                set("Cache-Control", "no-store")
            }
            exchange.sendResponseHeaders(200, bodyBytes.size.toLong())
            exchange.responseBody.use { it.write(bodyBytes) }
            return
        }

        if (method == "GET" && (path == "/ping" || path == "/status")) {
            val caps = buildList {
                add("persisted-handoff")
                add("staged-handoff")
                add("direct-files")
                add("cookies-post")
                if (handler.hasFfmpeg()) add("ffmpeg-hls")
            }
            sendJson(
                exchange,
                200,
                PingResponse(
                    version = appVersion,
                    capabilities = caps,
                    authenticated = tokenValid
                )
            )
            return
        }

        val handoffAction = if (method == "POST") {
            when (path) {
                "/handoff/status" -> "status"
                "/handoff/commit" -> "commit"
                "/handoff/abort" -> "abort"
                else -> null
            }
        } else {
            null
        }

        if ((method == "POST" && path == "/add") || handoffAction != null) {
            if (!tokenValid) {
                sendJson(
                    exchange,
                    401,
                    ErrorResponse(
                        "unauthorized_client",
                        "Unauthorized client: pair the browser extension using your ARGON Bridge Key"
                    )
                )
                return
            }

            val bodyText = readBoundedBody(exchange, MAX_BODY_BYTES)
            if (bodyText == null) {
                sendJson(exchange, 413, ErrorResponse("payload_too_large", "Request body exceeds 2 MiB"))
                return
            }

            if (handoffAction != null) {
                handleHandoff(exchange, bodyText, handoffAction)
            } else {
                handleAdd(exchange, bodyText)
            }
            return
        }

        sendJson(exchange, 404, ErrorResponse("not_found"))
    }

    private fun handleHandoff(exchange: HttpExchange, bodyText: String, action: String) {
        val requestId = try {
            val obj = json.decodeFromString<JsonObject>(bodyText)
            obj["requestId"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        if (requestId == null) {
            sendJson(exchange, 400, ErrorResponse("invalid_request_id"))
            return
        }
        val result = handler.onHandoff(requestId, action)
        result.fold(
            onSuccess = { addResult ->
                if (addResult == null) {
                    sendJson(exchange, 200, AddResponse(status = "missing"))
                } else {
                    sendJson(
                        exchange,
                        200,
                        AddResponse(
                            status = if (addResult.awaitingBrowserCommit) "prepared" else "accepted",
                            taskId = addResult.taskId
                        )
                    )
                }
            },
            onFailure = {
                sendJson(exchange, 503, ErrorResponse("handoff_unavailable"))
            }
        )
    }

    private fun handleAdd(exchange: HttpExchange, bodyText: String) {
        val parsed = try {
            json.decodeFromString<BrowserDownloadPayload>(bodyText.trim())
        } catch (_: Exception) {
            sendJson(exchange, 400, ErrorResponse("invalid_json"))
            return
        }

        val urlTrim = parsed.url.trim()
        val isMagnet = urlTrim.startsWith("magnet:", ignoreCase = true)
        val validHttp = if (isMagnet) false else isValidHttpUrl(urlTrim)
        val isPlaylist = !isMagnet && (isStreamManifest(urlTrim) || parsed.streamKind == "HLS" || parsed.streamKind == "DASH")

        if ((!isMagnet && !validHttp) || (isPlaylist && !handler.hasFfmpeg())) {
            sendJson(
                exchange,
                400,
                ErrorResponse(
                    "unsupported_url",
                    "Use a direct HTTP/HTTPS file URL; install ffmpeg for HLS/DASH streams"
                )
            )
            return
        }

        val sanitizedHeaders = parsed.headers?.filter { (k, v) ->
            k.isNotBlank() && !k.contains('\r') && !k.contains('\n') && !v.contains('\r') && !v.contains('\n')
        }
        val sanitized = parsed.copy(
            url = urlTrim,
            filename = parsed.filename?.let { sanitizeFilename(it) },
            headers = sanitizedHeaders?.ifEmpty { null }
        )

        handler.onAddDownload(sanitized).fold(
            onSuccess = { res ->
                sendJson(
                    exchange,
                    200,
                    AddResponse(
                        status = if (res.awaitingBrowserCommit) "prepared" else "accepted",
                        taskId = res.taskId
                    )
                )
            },
            onFailure = {
                sendJson(
                    exchange,
                    503,
                    ErrorResponse(
                        "handoff_not_saved",
                        "ARGON could not save the task; keep the browser download"
                    )
                )
            }
        )
    }

    private inline fun <reified T> sendJson(exchange: HttpExchange, statusCode: Int, body: T) {
        val bytes = json.encodeToString(body).toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun readBoundedBody(exchange: HttpExchange, maxBytes: Int): String? {
        val stream = exchange.requestBody
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toString(StandardCharsets.UTF_8)
    }

    companion object {
        const val DEFAULT_PORT = 41523
        const val MAX_BODY_BYTES = 2 * 1024 * 1024

        fun isAllowedHost(host: String, port: Int): Boolean {
            return host == "127.0.0.1:$port" ||
                host == "localhost:$port" ||
                host == "[::1]:$port" ||
                host == "127.0.0.1" ||
                host == "localhost"
        }

        fun isExtensionOrigin(origin: String): Boolean {
            if (origin.contains('\r') || origin.contains('\n')) return false
            return origin.startsWith("chrome-extension://") ||
                origin.startsWith("moz-extension://") ||
                origin.startsWith("safari-web-extension://")
        }

        fun verifyToken(authHeader: String?, altHeader: String?, expected: String): Boolean {
            if (expected.isEmpty()) return false
            val raw = authHeader?.trim() ?: altHeader?.trim() ?: return false
            val candidate = if (raw.startsWith("Bearer ", ignoreCase = false)) {
                raw.removePrefix("Bearer ").trim()
            } else {
                raw
            }
            if (candidate.isEmpty()) return false
            return MessageDigest.isEqual(
                candidate.toByteArray(StandardCharsets.UTF_8),
                expected.toByteArray(StandardCharsets.UTF_8)
            )
        }

        fun isValidHttpUrl(raw: String): Boolean {
            val uri = try {
                URI(raw)
            } catch (_: Exception) {
                return false
            }
            val scheme = uri.scheme?.lowercase() ?: return false
            return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        }

        fun isStreamManifest(raw: String): Boolean {
            val lower = raw.substringBefore('?').substringBefore('#').lowercase()
            return lower.endsWith(".m3u8") || lower.endsWith(".mpd")
        }

        fun sanitizeFilename(raw: String): String {
            val leaf = raw.replace('\\', '/').substringAfterLast('/')
            val cleaned = leaf
                .replace(Regex("[\\u0000-\\u001F<>:\"/|?*]"), "_")
                .trim()
                .trimEnd('.', ' ')
            if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") return "download.bin"
            val base = cleaned.substringBefore('.').uppercase()
            val reserved = setOf(
                "CON", "PRN", "AUX", "NUL",
                "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
                "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
            )
            return if (base in reserved) "_$cleaned" else cleaned.take(220)
        }
    }
}
