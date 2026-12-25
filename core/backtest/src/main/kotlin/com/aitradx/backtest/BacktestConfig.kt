package com.aitradx.backtest

data class BacktestConfig(
    val initialCapital: Double,
    val feeRate: Double,
    val slippageBps: Double
) {
    init {
        require(initialCapital.isFinite() && initialCapital > 0.0)
        require(feeRate.isFinite() && feeRate >= 0.0 && feeRate < 1.0)
        require(slippageBps.isFinite() && slippageBps >= 0.0 && slippageBps < 10_000.0)
    }
}
