package com.aitradx.strategy

import com.aitradx.market.CandleValidator
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleSeriesValidator
import com.aitradx.quant.ExponentialMovingAverage

enum class MarketRegime { TREND_UP, TREND_DOWN, RANGE, INSUFFICIENT_DATA, INVALID_DATA, STALE_DATA }

data class ConfluenceConfig(
    val minimumAgreement: Int = 2,
    val minimumDirectionalScore: Double = 0.65,
    val maximumDataAgeMillis: Long = 120_000,
    val fastTrendPeriod: Int = 20,
    val slowTrendPeriod: Int = 50,
    val requireTrendAlignment: Boolean = true
) {
    init {
        require(minimumAgreement >= 1)
        require(minimumDirectionalScore.isFinite() && minimumDirectionalScore in 0.0..1.0)
        require(maximumDataAgeMillis > 0)
        require(fastTrendPeriod > 0 && slowTrendPeriod > fastTrendPeriod)
    }
}

/** A consensus score is a rule-agreement measure, not a calibrated probability. */
data class ConfluenceResult(
    val symbol: String,
    val direction: Direction,
    val agreementScore: Double,
    val regime: MarketRegime,
    val votes: List<StrategyEvaluation>,
    val blockedReasons: List<String>,
    val requiredAgreement: Int = 2,
    val requiredDirectionalScore: Double = 0.65,
    val voteWeights: Map<String, Double> = emptyMap()
)

class ConfluenceEngine(
    private val strategies: List<Strategy>,
    private val weights: Map<String, Double> = emptyMap(),
    private val config: ConfluenceConfig = ConfluenceConfig()
) {
    init {
        require(strategies.isNotEmpty())
        require(weights.values.all { it.isFinite() && it > 0.0 })
    }

    fun evaluate(context: StrategyContext): ConfluenceResult {
        if (context.symbol.isBlank() || context.nowMillis < 0) {
            return blocked(context.symbol, MarketRegime.INVALID_DATA, "invalid strategy context")
        }
        val closed = context.candles.filter { it.isClosed }
        val validationError = CandleSeriesValidator.validateClosedSeries(closed)
        if (validationError != null || closed.any { it.symbol != context.symbol }) {
            return blocked(context.symbol, MarketRegime.INVALID_DATA, validationError ?: "strategy symbol mismatch")
        }
        val interval = CandleInterval.fromWire(closed.first().interval)
            ?: return blocked(context.symbol, MarketRegime.INVALID_DATA, "unsupported candle interval")
        if (closed.zipWithNext().any { (a, b) -> b.openTime - a.openTime != interval.durationMillis }) {
            return blocked(context.symbol, MarketRegime.INVALID_DATA, "gapped strategy candle series")
        }
        val latest = closed.last()
        if (context.nowMillis < latest.closeTime ||
            context.nowMillis - latest.closeTime > config.maximumDataAgeMillis) {
            return blocked(context.symbol, MarketRegime.STALE_DATA, "market data is stale")
        }

        val fast = ExponentialMovingAverage(config.fastTrendPeriod).calculate(closed)
        val slow = ExponentialMovingAverage(config.slowTrendPeriod).calculate(closed)
        if (fast == null || slow == null) {
            return blocked(context.symbol, MarketRegime.INSUFFICIENT_DATA, "insufficient history for regime filter")
        }
        val regime = when {
            fast > slow -> MarketRegime.TREND_UP
            fast < slow -> MarketRegime.TREND_DOWN
            else -> MarketRegime.RANGE
        }
        // A strategy may fail independently; isolate it and accept at most one vote per strategy id.
        // Duplicate registrations must never manufacture extra consensus weight.
        val votes = strategies.mapNotNull { strategy ->
            runCatching { strategy.evaluate(context.copy(candles = closed)) }.getOrNull()
        }.filter {
            it.strategyId.isNotBlank() && it.symbol == context.symbol &&
                it.confidence.isFinite() && it.confidence in 0.0..1.0
        }.distinctBy { it.strategyId }
        val longScore = votes.filter { it.direction == Direction.LONG_BIAS }
            .sumOf { (weights[it.strategyId] ?: 1.0) * it.confidence }
        val shortScore = votes.filter { it.direction == Direction.SHORT_BIAS }
            .sumOf { (weights[it.strategyId] ?: 1.0) * it.confidence }
        val totalWeight = votes.sumOf { weights[it.strategyId] ?: 1.0 }
        if (totalWeight <= 0.0) return blocked(context.symbol, regime, "no valid strategy votes")

        val direction = when {
            votes.count { it.direction == Direction.LONG_BIAS } >= config.minimumAgreement &&
                longScore / totalWeight >= config.minimumDirectionalScore -> Direction.LONG_BIAS
            votes.count { it.direction == Direction.SHORT_BIAS } >= config.minimumAgreement &&
                shortScore / totalWeight >= config.minimumDirectionalScore -> Direction.SHORT_BIAS
            else -> Direction.NEUTRAL
        }
        val reasons = mutableListOf<String>()
        if (direction == Direction.NEUTRAL) reasons += "insufficient directional consensus"
        if (config.requireTrendAlignment && direction == Direction.LONG_BIAS && regime != MarketRegime.TREND_UP) {
            reasons += "long signal blocked by trend regime"
        }
        if (config.requireTrendAlignment && direction == Direction.SHORT_BIAS && regime != MarketRegime.TREND_DOWN) {
            reasons += "short signal blocked by trend regime"
        }
        val accepted = if (reasons.isEmpty()) direction else Direction.NEUTRAL
        val score = when (accepted) {
            Direction.LONG_BIAS -> longScore / totalWeight
            Direction.SHORT_BIAS -> shortScore / totalWeight
            Direction.NEUTRAL -> maxOf(longScore, shortScore) / totalWeight
        }.coerceIn(0.0, 1.0)
        return ConfluenceResult(
            symbol = context.symbol,
            direction = accepted,
            agreementScore = score,
            regime = regime,
            votes = votes,
            blockedReasons = reasons,
            requiredAgreement = config.minimumAgreement,
            requiredDirectionalScore = config.minimumDirectionalScore,
            voteWeights = votes.associate { it.strategyId to (weights[it.strategyId] ?: 1.0) }
        )
    }

    private fun blocked(symbol: String, regime: MarketRegime, reason: String) =
        ConfluenceResult(
            symbol = symbol,
            direction = Direction.NEUTRAL,
            agreementScore = 0.0,
            regime = regime,
            votes = emptyList(),
            blockedReasons = listOf(reason),
            requiredAgreement = config.minimumAgreement,
            requiredDirectionalScore = config.minimumDirectionalScore
        )
}
