package com.aitradx.quant

import com.aitradx.market.Candle

fun interface Indicator { fun calculate(candles: List<Candle>): Double? }

class SimpleMovingAverage(private val period: Int) : Indicator {
    init { require(period > 0) }
    override fun calculate(candles: List<Candle>): Double? {
        val closed = IndicatorSeries.closed(candles) ?: return null
        if (closed.size < period) return null
        return closed.takeLast(period).map { it.close }.average()
    }
}