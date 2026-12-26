package com.aitradx.provider

import java.net.URI

data class ProviderConfig(
    val id: String,
    val endpoint: String,
    val model: String,
    val enabled: Boolean,
    val timeoutMillis: Long
) {
    init {
        require(id.isNotBlank() && model.isNotBlank())
        require(timeoutMillis > 0)

        val uri = runCatching { URI(endpoint) }.getOrNull()
        require(
            uri != null &&
                uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.rawUserInfo == null &&
                uri.rawQuery == null &&
                uri.rawFragment == null
        ) { "Provider endpoint must be a valid HTTPS URL without embedded credentials, query, or fragment" }
    }
}

data class ProviderRequest(
    val prompt: String,
    val maxTokens: Int,
    val requestId: String
) {
    init {
        require(prompt.isNotBlank())
        require(maxTokens > 0)
        require(requestId.isNotBlank())
    }
}

data class ProviderResponse(
    val text: String,
    val inputTokens: Int?,
    val outputTokens: Int?,
    val latencyMillis: Long
) {
    init {
        require(inputTokens == null || inputTokens >= 0)
        require(outputTokens == null || outputTokens >= 0)
        require(latencyMillis >= 0)
    }
}

interface ProviderAdapter {
    val providerId: String
    suspend fun complete(request: ProviderRequest): ProviderResponse
}
