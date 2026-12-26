package com.aitradx.quant

import com.aitradx.market.Candle

/** Wilder's Average Directional Index, bounded to 0..100. */
class AverageDirectionalIndex(private val period: Int = 14) : Indicator {
    init { require(period > 1) }
    override fun calculate(candles: List<Candle>): Double? {
        val closed = IndicatorSeries.closed(candles) ?: return null
        if (closed.size < period * 2) return null
        val tr = ArrayList<Double>()
        val plus = ArrayList<Double>()
        val minus = ArrayList<Double>()
        for (i in 1 until closed.size) {
            val previous = closed[i - 1]
            val current = closed[i]
            val up = current.high - previous.high
            val down = previous.low - current.low
            tr += maxOf(current.high - current.low,
                kotlin.math.abs(current.high - previous.close),
                kotlin.math.abs(current.low - previous.close))
            plus += if (up > down && up > 0.0) up else 0.0
            minus += if (down > up && down > 0.0) down else 0.0
        }
        var smoothTr = tr.take(period).sum()
        var smoothPlus = plus.take(period).sum()
        var smoothMinus = minus.take(period).sum()
        val dxValues = ArrayList<Double>()
        for (i in period - 1 until tr.size) {
            if (i >= period) {
                smoothTr += tr[i] - smoothTr / period
                smoothPlus += plus[i] - smoothPlus / period
                smoothMinus += minus[i] - smoothMinus / period
            }
            if (smoothTr <= 0.0) return null
            val plusDi = 100.0 * smoothPlus / smoothTr
            val minusDi = 100.0 * smoothMinus / smoothTr
            val denominator = plusDi + minusDi
            val dx = if (denominator <= 0.0) 0.0
                else 100.0 * kotlin.math.abs(plusDi - minusDi) / denominator
            if (!dx.isFinite()) return null
            dxValues += dx
        }
        if (dxValues.size < period) return null
        var adx = dxValues.take(period).average()
        dxValues.drop(period).forEach { adx = (adx * (period - 1) + it) / period }
        return adx.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
    }
}