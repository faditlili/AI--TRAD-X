package com.aitradx.quant

import com.aitradx.market.Candle

class ExponentialMovingAverage(private val period: Int) : Indicator {
    init { require(period > 0) }
    override fun calculate(candles: List<Candle>): Double? {
        val closes = IndicatorSeries.closed(candles)?.map { it.close } ?: return null
        if (closes.size < period) return null
        val seed = closes.take(period).average()
        val alpha = 2.0 / (period + 1.0)
        return closes.drop(period).fold(seed) { ema, price -> alpha * price + (1.0 - alpha) * ema }
            .takeIf { it.isFinite() }
    }
}