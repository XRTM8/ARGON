package com.argon.desktop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BrowserHeaderForwardingTest {

    @Test
    fun buildsHeadersJsonWithCookiesUserAgentAndReferer() {
        val payload = BrowserDownloadPayload(
            url = "https://tunnel5.dlproxy.uk/download/example",
            filename = "Besiege.rar",
            headers = mapOf(
                "Cookie" to "session=abc123",
                "User-Agent" to "Mozilla/5.0",
            ),
            referer = "https://datanodes.to/game",
            requestId = "req-1",
        )
        val raw = buildHeadersJson(payload)
        assertNotNull(raw)
        val obj = Json.parseToJsonElement(raw).jsonObject
        assertEquals("session=abc123", obj["Cookie"]?.jsonPrimitive?.content)
        assertEquals("Mozilla/5.0", obj["User-Agent"]?.jsonPrimitive?.content)
        assertEquals("https://datanodes.to/game", obj["Referer"]?.jsonPrimitive?.content)
    }

    @Test
    fun returnsNullWhenNoHeadersProvided() {
        val payload = BrowserDownloadPayload(url = "https://example.com/file.zip")
        assertNull(buildHeadersJson(payload))
    }
}
