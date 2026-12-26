package com.aitradx.quant

import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleValidator
import com.aitradx.market.StaleDataPolicy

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

/** Classifies only a single, contiguous, validated closed-candle series. */
class MarketRegimeClassifier(private val policy: MarketRegimePolicy = MarketRegimePolicy()) {
    /**
     * Freshness-aware entry point for live/provider data.
     * Both the receive time and newest closed candle time must be fresh.
     */
    fun classify(
        candles: List<Candle>,
        receivedAtMillis: Long,
        nowMillis: Long,
        stalePolicy: StaleDataPolicy
    ): MarketRegimeResult {
        if (receivedAtMillis < 0 || nowMillis < 0) {
            return unclassified("invalid data freshness timestamps")
        }
        if (stalePolicy.isStale(receivedAtMillis, nowMillis)) {
            return unclassified("market candle batch is stale or future-dated")
        }
        val newestClosedCandleTime = candles.asSequence()
            .filter { it.isClosed }
            .maxOfOrNull { it.closeTime }
        if (newestClosedCandleTime != null &&
            (newestClosedCandleTime < 0 || stalePolicy.isStale(newestClosedCandleTime, nowMillis))
        ) {
            return unclassified("market candle batch is stale or future-dated")
        }
        return classify(candles)
    }

    fun classify(candles: List<Candle>): MarketRegimeResult {
        val closed = candles.filter { it.isClosed }
        val minimum = maxOf(policy.adxPeriod * 2 + 1, policy.slowEmaPeriod, 2)
        if (closed.size < minimum) return unclassified("insufficient closed-candle history")

        if (closed.any { CandleValidator.validate(it).isNotEmpty() }) {
            return unclassified("invalid candle in input series")
        }
        val first = closed.first()
        if (closed.any { it.symbol != first.symbol || it.interval != first.interval }) {
            return unclassified("mixed symbols or timeframes")
        }
        val interval = CandleInterval.fromWire(first.interval)
            ?: return unclassified("unsupported candle timeframe")
        if (closed.any { it.closeTime - it.openTime + 1L != interval.durationMillis }) {
            return unclassified("candle duration does not match timeframe")
        }
        if (closed.zipWithNext().any { (a, b) ->
                b.openTime <= a.openTime || b.closeTime <= a.closeTime
            }) {
            return unclassified("non-monotonic or duplicate candle timestamps")
        }
        if (closed.zipWithNext().any { (a, b) ->
                b.openTime - a.openTime != interval.durationMillis
            }) {
            return unclassified("missing or irregular candles in input series")
        }

        val adx = AverageDirectionalIndex(policy.adxPeriod).calculate(closed)
        val atr = AverageTrueRange(policy.adxPeriod).calculate(closed)
        val last = closed.last().close
        val atrPct = atr?.let { it / last * 100.0 }
        val fast = ExponentialMovingAverage(policy.fastEmaPeriod).calculate(closed)
        val slow = ExponentialMovingAverage(policy.slowEmaPeriod).calculate(closed)
        if (listOf(adx, atrPct, fast, slow).any { it == null || !it.isFinite() }) {
            return MarketRegimeResult(
                MarketRegime.UNCLASSIFIED, adx, atrPct, fast, slow,
                listOf("indicator values unavailable")
            )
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

    private fun unclassified(reason: String) = MarketRegimeResult(
        MarketRegime.UNCLASSIFIED, null, null, null, null, listOf(reason)
    )
}
