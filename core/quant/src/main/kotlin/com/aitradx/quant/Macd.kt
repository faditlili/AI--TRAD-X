package com.aitradx.quant

import com.aitradx.market.Candle

data class MacdValue(val macd: Double, val signal: Double, val histogram: Double)

class Macd(private val fast: Int = 12, private val slow: Int = 26, private val signalPeriod: Int = 9) {
    init { require(fast > 0 && slow > fast && signalPeriod > 0) }

    fun calculate(candles: List<Candle>): MacdValue? {
        val prices = IndicatorSeries.closed(candles)?.map { it.close } ?: return null
        if (prices.size < slow + signalPeriod) return null

        fun ema(values: List<Double>, period: Int): List<Double> {
            if (values.size < period) return emptyList()
            val alpha = 2.0 / (period + 1.0)
            val result = ArrayList<Double>()
            var current = values.take(period).average()
            result += current
            values.drop(period).forEach {
                current = alpha * it + (1.0 - alpha) * current
                result += current
            }
            return result
        }

        val fastEma = ema(prices, fast)
        val slowEma = ema(prices, slow)
        val offset = slow - fast
        val line = slowEma.indices.map { fastEma[it + offset] - slowEma[it] }
        val signal = ema(line, signalPeriod).lastOrNull() ?: return null
        val macd = line.last()
        if (!macd.isFinite() || !signal.isFinite()) return null
        return MacdValue(macd, signal, macd - signal)
    }
}