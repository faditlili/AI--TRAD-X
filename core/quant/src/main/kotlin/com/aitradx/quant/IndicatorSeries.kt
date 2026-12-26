package com.aitradx.quant

import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleSeriesValidator

/** Shared gate: ignore open bars, reject invalid, mixed, unordered or gapped closed series. */
internal object IndicatorSeries {
    fun closed(candles: List<Candle>): List<Candle>? {
        val closed = candles.filter { it.isClosed }
        if (closed.isEmpty() || CandleSeriesValidator.validateClosedSeries(closed) != null) return null
        val interval = CandleInterval.fromWire(closed.first().interval) ?: return null
        if (closed.zipWithNext().any { (a, b) -> b.openTime - a.openTime != interval.durationMillis }) return null
        return closed
    }
}