package com.aitradx.quant

import kotlin.math.sqrt

data class PriceObservation(val timestamp: Long, val close: Double) {
    init { require(timestamp >= 0); require(close.isFinite() && close > 0.0) }
}

data class CrossAssetRiskSnapshot(
    val benchmarkSymbol: String,
    val symbols: List<String>,
    val correlationMatrix: Map<String, Map<String, Double?>>,
    val betaToBenchmark: Map<String, Double?>,
    val annualizedVolatility: Map<String, Double?>,
    val observationsBySymbol: Map<String, Int>,
    val asOfTimestamp: Long
)

/** Timestamp-aligned returns. Gaps are never treated as single-period returns or forward-filled. */
object CrossAssetRiskAnalytics {
    private data class ReturnPoint(val fromTimestamp: Long, val toTimestamp: Long, val value: Double)
    private data class IntervalKey(val from: Long, val to: Long)

    fun calculate(
        priceHistory: Map<String, List<PriceObservation>>,
        benchmarkSymbol: String,
        periodMillis: Long,
        periodsPerYear: Double,
        minimumObservations: Int = 20
    ): CrossAssetRiskSnapshot {
        require(benchmarkSymbol.isNotBlank() && benchmarkSymbol in priceHistory)
        require(periodMillis > 0L)
        require(periodsPerYear.isFinite() && periodsPerYear > 0.0)
        require(minimumObservations >= 2 && priceHistory.isNotEmpty())
        val histories = priceHistory.toSortedMap()
        histories.forEach { (symbol, observations) ->
            require(symbol.isNotBlank() && observations.size >= 2)
            require(observations.zipWithNext().all { (a, b) -> b.timestamp > a.timestamp }) {
                "timestamps must be strictly increasing for $symbol"
            }
        }
        val returns = histories.mapValues { (_, observations) ->
            observations.zipWithNext { previous, current ->
                ReturnPoint(previous.timestamp, current.timestamp, current.close / previous.close - 1.0)
            }.filter { it.toTimestamp - it.fromTimestamp == periodMillis && it.value.isFinite() }
        }
        val benchmark = returns.getValue(benchmarkSymbol).associateBy {
            IntervalKey(it.fromTimestamp, it.toTimestamp)
        }
        val beta = LinkedHashMap<String, Double?>()
        val volatility = LinkedHashMap<String, Double?>()
        val counts = LinkedHashMap<String, Int>()
        val correlations = LinkedHashMap<String, Map<String, Double?>>()

        histories.keys.forEach { symbol ->
            val points = returns.getValue(symbol)
            counts[symbol] = points.size
            volatility[symbol] = if (points.size >= minimumObservations) {
                sampleStdDev(points.map { it.value }) * sqrt(periodsPerYear)
            } else null
            val alignedBenchmark = points.mapNotNull { point ->
                benchmark[IntervalKey(point.fromTimestamp, point.toTimestamp)]?.value?.let { point.value to it }
            }
            beta[symbol] = if (alignedBenchmark.size >= minimumObservations) {
                val asset = alignedBenchmark.map { it.first }
                val benchmarkValues = alignedBenchmark.map { it.second }
                val variance = sampleVariance(benchmarkValues)
                if (variance > 0.0) sampleCovariance(asset, benchmarkValues) / variance else null
            } else null

            val row = LinkedHashMap<String, Double?>()
            histories.keys.forEach { other ->
                val otherByInterval = returns.getValue(other).associateBy {
                    IntervalKey(it.fromTimestamp, it.toTimestamp)
                }
                val pairs = points.mapNotNull { point ->
                    otherByInterval[IntervalKey(point.fromTimestamp, point.toTimestamp)]?.let { point.value to it.value }
                }
                row[other] = if (pairs.size >= minimumObservations) {
                    pearson(pairs.map { it.first }, pairs.map { it.second })
                } else null
            }
            correlations[symbol] = row
        }
        return CrossAssetRiskSnapshot(
            benchmarkSymbol, histories.keys.toList(), correlations, beta, volatility,
            counts, histories.values.maxOf { it.last().timestamp }
        )
    }

    private fun pearson(x: List<Double>, y: List<Double>): Double? {
        val denominator = sampleStdDev(x) * sampleStdDev(y)
        return if (denominator > 0.0) (sampleCovariance(x, y) / denominator).coerceIn(-1.0, 1.0) else null
    }

    private fun sampleCovariance(x: List<Double>, y: List<Double>): Double {
        require(x.size == y.size && x.size >= 2)
        val meanX = x.average()
        val meanY = y.average()
        return x.indices.sumOf { (x[it] - meanX) * (y[it] - meanY) } / (x.size - 1)
    }

    private fun sampleVariance(values: List<Double>): Double {
        val mean = values.average()
        return values.sumOf { (it - mean) * (it - mean) } / (values.size - 1)
    }

    private fun sampleStdDev(values: List<Double>): Double = sqrt(sampleVariance(values))
}
