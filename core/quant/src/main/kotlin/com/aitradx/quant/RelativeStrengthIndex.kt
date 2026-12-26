package com.aitradx.quant

import com.aitradx.market.Candle

class RelativeStrengthIndex(private val period: Int) : Indicator {
    init { require(period > 0) }
    override fun calculate(candles: List<Candle>): Double? {
        val closes = IndicatorSeries.closed(candles)?.map { it.close } ?: return null
        if (closes.size < period + 1) return null
        val changes = closes.zipWithNext { a, b -> b - a }
        var gain = changes.take(period).filter { it > 0 }.sum() / period
        var loss = kotlin.math.abs(changes.take(period).filter { it < 0 }.sum()) / period
        changes.drop(period).forEach { delta ->
            gain = (gain * (period - 1) + maxOf(delta, 0.0)) / period
            loss = (loss * (period - 1) + maxOf(-delta, 0.0)) / period
        }
        if (loss == 0.0) return if (gain == 0.0) 50.0 else 100.0
        return (100.0 - 100.0 / (1.0 + gain / loss)).takeIf { it.isFinite() }
    }
}