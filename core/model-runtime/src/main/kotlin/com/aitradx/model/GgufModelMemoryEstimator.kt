package com.aitradx.model

import java.io.File

/** Conservative CPU memory estimate matching the native backend's 2048-token F16 KV profile. */
object GgufModelMemoryEstimator {
    private const val CONTEXT_TOKENS = 2048L
    private const val KV_ELEMENT_BYTES = 2L
    private const val WORKSPACE_RESERVE_BYTES = 512L * 1024 * 1024
    private const val SAFETY_MARGIN_BYTES = 512L * 1024 * 1024

    fun estimate(file: File): ModelMemoryEstimate? {
        val model = GgufHeaderVerifier.inspect(file) ?: return null
        val architecture = model.architecture ?: return null
        val layers = model.layerCount ?: return null
        val embedding = model.embeddingLength ?: return null
        val heads = model.attentionHeadCount ?: return null
        val kvHeads = model.keyValueHeadCount ?: heads
        val declaredContext = model.contextLength ?: return null
        if (architecture.isBlank() || layers <= 0L || embedding <= 0L || heads <= 0L ||
            kvHeads <= 0L || declaredContext < CONTEXT_TOKENS || embedding % heads != 0L) return null
        val inferredDimension = embedding / heads
        val headDimension = maxOf(model.keyLength ?: inferredDimension, model.valueLength ?: inferredDimension)
        if (headDimension <= 0L) return null
        return runCatching {
            ModelMemoryEstimate(
                residentWeightsBytes = model.fileSize,
                layerCount = layers,
                keyValueHeadCount = kvHeads,
                headDimension = headDimension,
                contextTokens = CONTEXT_TOKENS,
                bytesPerKeyValueElement = KV_ELEMENT_BYTES,
                workspaceBytes = WORKSPACE_RESERVE_BYTES,
                safetyMarginBytes = SAFETY_MARGIN_BYTES
            )
        }.getOrNull()
    }
}
