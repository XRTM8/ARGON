package com.argon.desktop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BrowserBridgeServerTest {

    private val token = "br_test_secret_token_0123456789abcdef"
    private val receivedPayloads = mutableListOf<BrowserDownloadPayload>()
    private val receivedHandoffs = mutableListOf<Pair<String, String>>()
    private var ffmpegEnabled = false

    private lateinit var server: BrowserBridgeServer
    private lateinit var baseUrl: String
    private val client = HttpClient.newHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setUp() {
        receivedPayloads.clear()
        receivedHandoffs.clear()
        ffmpegEnabled = false

        server = BrowserBridgeServer(
            expectedToken = { token },
            port = 0, // ephemeral loopback port
            appVersion = "4.0.0-test",
            handler = object : BrowserBridgeHandler {
                override fun hasFfmpeg(): Boolean = ffmpegEnabled
                override fun onAddDownload(payload: BrowserDownloadPayload): Result<BridgeAddResult> {
                    receivedPayloads.add(payload)
                    return Result.success(
                        BridgeAddResult(
                            taskId = "dl_${receivedPayloads.size}",
                            awaitingBrowserCommit = payload.requestId != null
                        )
                    )
                }

                override fun onHandoff(requestId: String, action: String): Result<BridgeAddResult?> {
                    receivedHandoffs.add(requestId to action)
                    return if (requestId == "known_req") {
                        Result.success(BridgeAddResult("dl_known", awaitingBrowserCommit = action == "status"))
                    } else {
                        Result.success(null)
                    }
                }
            }
        )
        val boundPort = server.start()
        baseUrl = "http://127.0.0.1:$boundPort"
    }

    @AfterTest
    fun tearDown() {
        server.stop()
    }

    @Test
    fun pingReturnsCapabilitiesAndAuthState() {
        val unauthResp = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/ping")).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, unauthResp.statusCode())
        val unauthJson = json.parseToJsonElement(unauthResp.body()).jsonObject
        assertEquals("ok", unauthJson["status"]?.jsonPrimitive?.content)
        assertEquals("ARGON", unauthJson["app"]?.jsonPrimitive?.content)
        assertFalse(unauthJson["authenticated"]?.jsonPrimitive?.boolean ?: true)
        assertTrue(
            unauthJson["capabilities"]!!.jsonArray.any { it.jsonPrimitive.content == "persisted-handoff" }
        )

        ffmpegEnabled = true
        val authResp = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/ping"))
                .header("Authorization", "Bearer $token")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, authResp.statusCode())
        val authJson = json.parseToJsonElement(authResp.body()).jsonObject
        assertTrue(authJson["authenticated"]?.jsonPrimitive?.boolean ?: false)
        assertTrue(
            authJson["capabilities"]!!.jsonArray.any { it.jsonPrimitive.content == "ffmpeg-hls" }
        )
    }

    @Test
    fun addRejectsUnauthorizedAndInvalidToken() {
        val body = """{"url":"https://example.com/file.zip"}"""

        val noAuth = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/add"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(401, noAuth.statusCode())

        val wrongAuth = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/add"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer wrong_token_value")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(401, wrongAuth.statusCode())
        assertTrue(receivedPayloads.isEmpty())
    }

    @Test
    fun addAcceptsAuthorizedPayloadAndSanitizesFilename() {
        val body = """
            {
              "url": "https://cdn.example.com/archive.zip",
              "filename": "../../CON.zip",
              "headers": { "Referer": "https://example.com/", "Cookie": "session=abc" },
              "method": "POST",
              "postBody": "token=123",
              "requestId": "req_1"
            }
        """.trimIndent()

        val resp = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/add"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $token")
                .header("Origin", "chrome-extension://ikdgdlmiillcilhcjcbmplacomoiemhk")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, resp.statusCode())
        assertEquals(
            "chrome-extension://ikdgdlmiillcilhcjcbmplacomoiemhk",
            resp.headers().firstValue("Access-Control-Allow-Origin").orElse(null)
        )
        val parsed = json.parseToJsonElement(resp.body()).jsonObject
        assertEquals("prepared", parsed["status"]?.jsonPrimitive?.content)
        assertEquals("dl_1", parsed["taskId"]?.jsonPrimitive?.content)

        val saved = receivedPayloads.single()
        assertEquals("https://cdn.example.com/archive.zip", saved.url)
        assertEquals("_CON.zip", saved.filename)
        assertEquals("session=abc", saved.headers?.get("Cookie"))
        assertEquals("POST", saved.method)
        assertEquals("token=123", saved.postBody)
    }

    @Test
    fun addAcceptsMagnetAndBlocksPlaylistsWithoutFfmpeg() {
        val magnetResp = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/add"))
                .header("Content-Type", "application/json")
                .header("X-Argon-Token", token)
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        """{"url":"magnet:?xt=urn:btih:da39a3ee5e6b4b0d3255bfef95601890afd80709"}"""
                    )
                )
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, magnetResp.statusCode())

        val hlsResp = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/add"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $token")
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        """{"url":"https://cdn.example.com/live/master.m3u8"}"""
                    )
                )
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(400, hlsResp.statusCode())
    }

    @Test
    fun blocksNonExtensionOriginAndHandlesHandoff() {
        val forbidden = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/ping"))
                .header("Origin", "https://evil.example.com")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(403, forbidden.statusCode())

        val commit = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/handoff/commit"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $token")
                .POST(HttpRequest.BodyPublishers.ofString("""{"requestId":"known_req"}"""))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, commit.statusCode())
        val commitJson = json.parseToJsonElement(commit.body()).jsonObject
        assertEquals("accepted", commitJson["status"]?.jsonPrimitive?.content)
        assertEquals("known_req" to "commit", receivedHandoffs.single())

        val missing = client.send(
            HttpRequest.newBuilder(URI("$baseUrl/handoff/status"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer $token")
                .POST(HttpRequest.BodyPublishers.ofString("""{"requestId":"unknown_req"}"""))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        )
        assertEquals(200, missing.statusCode())
        assertEquals(
            "missing",
            json.parseToJsonElement(missing.body()).jsonObject["status"]?.jsonPrimitive?.content
        )
    }

    @Test
    fun verifyTokenIsConstantTimeAndRejectsEmpty() {
        assertTrue(BrowserBridgeServer.verifyToken("Bearer $token", null, token))
        assertTrue(BrowserBridgeServer.verifyToken(null, token, token))
        assertFalse(BrowserBridgeServer.verifyToken("Bearer $token", null, ""))
        assertFalse(BrowserBridgeServer.verifyToken("bearer $token", null, token))
        assertFalse(BrowserBridgeServer.verifyToken(null, null, token))
        assertTrue(NativeMessagingHost.isValidChromiumExtensionId("ikdgdlmiillcilhcjcbmplacomoiemhk"))
        assertFalse(NativeMessagingHost.isValidChromiumExtensionId("invalid-id"))
        assertNotNull(BrowserBridgeServer.sanitizeFilename("report.pdf"))
    }
}
