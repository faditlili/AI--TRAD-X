package com.aitradx.provider

data class TokenUsage(
    val inputTokens: Long,
    val outputTokens: Long,
    val estimatedCostMicros: Long
) {
    init {
        require(inputTokens >= 0 && outputTokens >= 0 && estimatedCostMicros >= 0)
    }

    val totalTokens: Long
        get() = Math.addExact(inputTokens, outputTokens)
}
