package com.aitradx.strategy

import com.aitradx.quant.AverageDirectionalIndex
import com.aitradx.quant.ChaikinMoneyFlow
import com.aitradx.quant.ExponentialMovingAverage
import com.aitradx.quant.Macd

/**
 * Trend-continuation candidate requiring directional strength, EMA alignment,
 * MACD momentum and signed money-flow confirmation. Score is heuristic, not probability.
 */
class TrendContinuationStrategy(
    private val fastPeriod: Int = 12,
    private val slowPeriod: Int = 26,
    private val adxPeriod: Int = 14,
    private val flowPeriod: Int = 20,
    private val minimumAdx: Double = 22.0,
    private val minimumAbsoluteFlow: Double = 0.05
) : Strategy {
    init {
        require(fastPeriod > 0 && slowPeriod > fastPeriod)
        require(adxPeriod > 1 && flowPeriod > 1)
        require(minimumAdx.isFinite() && minimumAdx in 0.0..100.0)
        require(minimumAbsoluteFlow.isFinite() && minimumAbsoluteFlow in 0.0..1.0)
    }

    override fun evaluate(context: StrategyContext): StrategyEvaluation {
        val candles = context.candles.filter { it.isClosed }.sortedBy { it.closeTime }
        fun neutral(reason: String) = StrategyEvaluation(
            "trend-continuation", context.symbol, Direction.NEUTRAL, 0.0, listOf(reason)
        )
        if (candles.size < maxOf(slowPeriod + 9, adxPeriod * 2, flowPeriod)) {
            return neutral("insufficient closed candles for trend confirmation")
        }
        val fast = ExponentialMovingAverage(fastPeriod).calculate(candles) ?: return neutral("fast EMA unavailable")
        val slow = ExponentialMovingAverage(slowPeriod).calculate(candles) ?: return neutral("slow EMA unavailable")
        val adx = AverageDirectionalIndex(adxPeriod).calculate(candles) ?: return neutral("ADX unavailable")
        val flow = ChaikinMoneyFlow(flowPeriod).calculate(candles) ?: return neutral("money-flow unavailable")
        val macd = Macd(fastPeriod, slowPeriod, 9).calculate(candles) ?: return neutral("MACD unavailable")
        if (adx < minimumAdx) return neutral("trend strength below ADX threshold")

        val direction = when {
            fast > slow && macd.histogram > 0.0 && flow >= minimumAbsoluteFlow -> Direction.LONG_BIAS
            fast < slow && macd.histogram < 0.0 && flow <= -minimumAbsoluteFlow -> Direction.SHORT_BIAS
            else -> Direction.NEUTRAL
        }
        if (direction == Direction.NEUTRAL) return neutral("trend, momentum and money flow do not agree")
        val score = (0.60 + (adx / 100.0) * 0.25 + kotlin.math.abs(flow) * 0.10).coerceIn(0.0, 0.95)
        return StrategyEvaluation(
            "trend-continuation", context.symbol, direction, score,
            listOf("EMA alignment", "MACD histogram confirmation", "ADX trend strength", "Chaikin money-flow confirmation")
        )
    }
}
