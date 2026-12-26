package com.aitradx.model

/**
 * Runtime memory estimate based on resident weights and the model's KV-cache shape.
 * Values must come from a validated model manifest/parser or a trusted backend profile;
 * file size alone is deliberately not accepted as an estimate.
 */
data class ModelMemoryEstimate(
    val residentWeightsBytes: Long,
    val layerCount: Long,
    val keyValueHeadCount: Long,
    val headDimension: Long,
    val contextTokens: Long,
    val bytesPerKeyValueElement: Long,
    val workspaceBytes: Long = 0,
    val gpuReservationBytes: Long = 0,
    val safetyMarginBytes: Long = 0
) {
    init {
        require(residentWeightsBytes > 0)
        require(layerCount > 0 && keyValueHeadCount > 0 && headDimension > 0)
        require(contextTokens > 0 && bytesPerKeyValueElement > 0)
        require(workspaceBytes >= 0 && gpuReservationBytes >= 0 && safetyMarginBytes >= 0)
    }

    /** Returns null on arithmetic overflow rather than underestimating memory. */
    fun requiredBytes(allowGpu: Boolean): Long? = try {
        val kv = Math.multiplyExact(
            Math.multiplyExact(
                Math.multiplyExact(
                    Math.multiplyExact(layerCount, keyValueHeadCount),
                    headDimension
                ),
                contextTokens
            ),
            Math.multiplyExact(bytesPerKeyValueElement, 2L) // K and V
        )
        var total = Math.addExact(residentWeightsBytes, kv)
        total = Math.addExact(total, workspaceBytes)
        total = Math.addExact(total, safetyMarginBytes)
        if (allowGpu) total = Math.addExact(total, gpuReservationBytes)
        total
    } catch (_: ArithmeticException) {
        null
    }
}

data class ModelLoadDecision(
    val allowed: Boolean,
    val budgetBytes: Long,
    val reason: String,
    val requiredBytes: Long? = null
)

class ModelMemoryArbiter(private val reserveBytes: Long = 512L * 1024 * 1024) {
    init { require(reserveBytes >= 0) }

    /** Raw available memory path; the arbiter applies its reserve exactly once. */
    fun decide(
        availableBytes: Long,
        estimate: ModelMemoryEstimate?,
        allowGpu: Boolean
    ): ModelLoadDecision {
        if (availableBytes < 0) return ModelLoadDecision(false, 0, "invalid memory observation")
        val budget = (availableBytes - reserveBytes).coerceAtLeast(0)
        return decideWithinBudget(budget, estimate, allowGpu)
    }

    /**
     * Applies an already-derived device budget (for example RuntimeBudget's 35%).
     * No second reserve is subtracted here.
     */
    fun decideWithinBudget(
        budgetBytes: Long,
        estimate: ModelMemoryEstimate?,
        allowGpu: Boolean
    ): ModelLoadDecision {
        if (budgetBytes < 0) return ModelLoadDecision(false, 0, "invalid memory budget")
        if (estimate == null) return ModelLoadDecision(false, 0, "model memory estimate unavailable")
        val required = estimate.requiredBytes(allowGpu)
            ?: return ModelLoadDecision(false, 0, "model memory estimate overflow")
        if (required > budgetBytes) {
            return ModelLoadDecision(false, budgetBytes, "estimated runtime memory exceeds available budget", required)
        }
        return ModelLoadDecision(true, budgetBytes, "estimated runtime memory within budget", required)
    }
}
