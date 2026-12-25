package com.aitradx.quant

import com.aitradx.market.Candle

/** Wilder's Average Directional Index, bounded to 0..100. */
class AverageDirectionalIndex(private val period: Int = 14) : Indicator {
    init { require(period > 1) }

    override fun calculate(candles: List<Candle>): Double? {
        val closed = candles.filter { it.isClosed }.sortedBy { it.closeTime }
        if (closed.size < period * 2) return null
        val trueRanges = ArrayList<Double>()
        val positiveMoves = ArrayList<Double>()
        val negativeMoves = ArrayList<Double>()
        for (i in 1 until closed.size) {
            val previous = closed[i - 1]
            val current = closed[i]
            val up = current.high - previous.high
            val down = previous.low - current.low
            trueRanges += maxOf(
                current.high - current.low,
                kotlin.math.abs(current.high - previous.close),
                kotlin.math.abs(current.low - previous.close)
            )
            positiveMoves += if (up > down && up > 0.0) up else 0.0
            negativeMoves += if (down > up && down > 0.0) down else 0.0
        }
        var smoothedTr = trueRanges.take(period).sum()
        var smoothedPlus = positiveMoves.take(period).sum()
        var smoothedMinus = negativeMoves.take(period).sum()
        val dxValues = ArrayList<Double>()
        for (i in period - 1 until trueRanges.size) {
            if (i >= period) {
                smoothedTr = smoothedTr - smoothedTr / period + trueRanges[i]
                smoothedPlus = smoothedPlus - smoothedPlus / period + positiveMoves[i]
                smoothedMinus = smoothedMinus - smoothedMinus / period + negativeMoves[i]
            }
            if (smoothedTr <= 0.0) return null
            val plusDi = 100.0 * smoothedPlus / smoothedTr
            val minusDi = 100.0 * smoothedMinus / smoothedTr
            val denominator = plusDi + minusDi
            val dx = if (denominator <= 0.0) 0.0 else 100.0 * kotlin.math.abs(plusDi - minusDi) / denominator
            if (!dx.isFinite()) return null
            dxValues += dx
        }
        if (dxValues.size < period) return null
        var adx = dxValues.take(period).average()
        dxValues.drop(period).forEach { dx -> adx = (adx * (period - 1) + dx) / period }
        return adx.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
    }
}
