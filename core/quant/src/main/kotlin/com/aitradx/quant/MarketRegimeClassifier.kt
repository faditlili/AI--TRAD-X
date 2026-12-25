package com.aitradx.quant

import com.aitradx.market.Candle

enum class MarketRegime { TRENDING_UP, TRENDING_DOWN, RANGE, HIGH_VOLATILITY, UNCLASSIFIED }

data class MarketRegimeResult(
    val regime: MarketRegime,
    val adx: Double?,
    val atrPercent: Double?,
    val fastEma: Double?,
    val slowEma: Double?,
    val reasons: List<String>
)

data class MarketRegimePolicy(
    val adxPeriod: Int = 14,
    val fastEmaPeriod: Int = 20,
    val slowEmaPeriod: Int = 50,
    val minimumTrendAdx: Double = 22.0,
    val maximumAtrPercent: Double = 5.0
) {
    init {
        require(adxPeriod > 1 && fastEmaPeriod > 0 && slowEmaPeriod > fastEmaPeriod)
        require(minimumTrendAdx.isFinite() && minimumTrendAdx in 0.0..100.0)
        require(maximumAtrPercent.isFinite() && maximumAtrPercent > 0.0)
    }
}

/** Classifies closed-candle regime; thresholds are configurable and not predictive guarantees. */
class MarketRegimeClassifier(private val policy: MarketRegimePolicy = MarketRegimePolicy()) {
    fun classify(candles: List<Candle>): MarketRegimeResult {
        val rawClosed = candles.filter { it.isClosed }
        val monotonic = rawClosed.zipWithNext().all { (a, b) -> b.closeTime > a.closeTime }
        val closed = rawClosed.sortedBy { it.closeTime }
        val minimum = maxOf(policy.adxPeriod * 2 + 1, policy.slowEmaPeriod, 2)
        if (closed.size < minimum || closed.any {
                !it.close.isFinite() || !it.high.isFinite() || !it.low.isFinite() ||
                    it.close <= 0.0 || it.high < it.low || it.close !in it.low..it.high
            }) {
            return MarketRegimeResult(MarketRegime.UNCLASSIFIED, null, null, null, null,
                listOf("insufficient or invalid closed-candle data"))
        }
        if (!monotonic) {
            return MarketRegimeResult(MarketRegime.UNCLASSIFIED, null, null, null, null,
                listOf("non-monotonic candle timestamps"))
        }
        val adx = AverageDirectionalIndex(policy.adxPeriod).calculate(closed)
        val atr = AverageTrueRange(policy.adxPeriod).calculate(closed)
        val last = closed.last().close
        val atrPct = atr?.let { it / last * 100.0 }
        val fast = ExponentialMovingAverage(policy.fastEmaPeriod).calculate(closed)
        val slow = ExponentialMovingAverage(policy.slowEmaPeriod).calculate(closed)
        if (listOf(adx, atrPct, fast, slow).any { it == null || !it.isFinite() }) {
            return MarketRegimeResult(MarketRegime.UNCLASSIFIED, adx, atrPct, fast, slow,
                listOf("indicator values unavailable"))
        }
        val regime = when {
            atrPct!! > policy.maximumAtrPercent -> MarketRegime.HIGH_VOLATILITY
            adx!! < policy.minimumTrendAdx -> MarketRegime.RANGE
            fast!! > slow!! -> MarketRegime.TRENDING_UP
            fast < slow -> MarketRegime.TRENDING_DOWN
            else -> MarketRegime.RANGE
        }
        val reason = when (regime) {
            MarketRegime.TRENDING_UP -> "ADX confirms trend strength and fast EMA is above slow EMA"
            MarketRegime.TRENDING_DOWN -> "ADX confirms trend strength and fast EMA is below slow EMA"
            MarketRegime.RANGE -> "trend strength is below threshold or EMA direction is neutral"
            MarketRegime.HIGH_VOLATILITY -> "ATR percentage exceeds volatility ceiling"
            MarketRegime.UNCLASSIFIED -> "market regime could not be classified"
        }
        return MarketRegimeResult(regime, adx, atrPct, fast, slow, listOf(reason))
    }
}
