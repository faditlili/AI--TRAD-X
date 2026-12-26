package com.aitradx.quant

import com.aitradx.market.Candle

/** Wilder-smoothed Average True Range. */
class AverageTrueRange(private val period: Int) : Indicator {
    init { require(period > 0) }
    override fun calculate(candles: List<Candle>): Double? {
        val closed = IndicatorSeries.closed(candles) ?: return null
        if (closed.size < period + 1) return null
        val ranges = closed.zipWithNext { previous, current ->
            maxOf(current.high - current.low,
                kotlin.math.abs(current.high - previous.close),
                kotlin.math.abs(current.low - previous.close))
        }
        var atr = ranges.take(period).average()
        ranges.drop(period).forEach { atr = (atr * (period - 1) + it) / period }
        return atr.takeIf { it.isFinite() && it >= 0.0 }
    }
}