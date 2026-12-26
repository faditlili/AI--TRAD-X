package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertFailsWith

class ProviderConfigTest {
    @Test
    fun rejectsPlainHttp() {
        assertFailsWith<IllegalArgumentException> {
            ProviderConfig("p", "http://example.com", "m", true, 1000)
        }
    }

    @Test
    fun rejectsMalformedHttpsAndEmbeddedCredentials() {
        listOf(
            "https://",
            "https:///missing-host",
            "https://user:secret@example.com/v1",
            "https://example.com/v1?api_key=secret",
            "https://example.com/v1#fragment"
        ).forEach { endpoint ->
            assertFailsWith<IllegalArgumentException> {
                ProviderConfig("p", endpoint, "m", true, 1000)
            }
        }
    }

    @Test
    fun acceptsValidHttpsEndpoint() {
        ProviderConfig("p", "https://api.example.com/v1", "m", true, 1000)
    }

    @Test
    fun rejectsInvalidRequestLimitsAndIdentifiers() {
        assertFailsWith<IllegalArgumentException> { ProviderRequest("", 10, "id") }
        assertFailsWith<IllegalArgumentException> { ProviderRequest("prompt", 0, "id") }
        assertFailsWith<IllegalArgumentException> { ProviderRequest("prompt", 10, " ") }
    }

    @Test
    fun rejectsNegativeResponseMetrics() {
        assertFailsWith<IllegalArgumentException> { ProviderResponse("ok", -1, 1, 10) }
        assertFailsWith<IllegalArgumentException> { ProviderResponse("ok", 1, -1, 10) }
        assertFailsWith<IllegalArgumentException> { ProviderResponse("ok", 1, 1, -1) }
    }
}
