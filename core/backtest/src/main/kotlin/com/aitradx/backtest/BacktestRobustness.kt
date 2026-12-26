package com.aitradx.backtest

import java.util.Random
import kotlin.math.sqrt
import kotlin.math.pow

data class MeanReturnInterval(
    val lower: Double,
    val upper: Double,
    val confidenceLevel: Double,
    val sampleSize: Int,
    val resamples: Int
)

data class BacktestRobustnessResult(
    val meanPeriodReturn: Double,
    val meanReturnInterval: MeanReturnInterval,
    val probabilisticSharpeRatio: Double?,
    val benchmarkSharpe: Double
)

/**
 * Statistical robustness diagnostics for an out-of-sample return series.
 * Bootstrap intervals describe sampling uncertainty; PSR is a model-based
 * probability and must not be interpreted as a guarantee of future returns.
 */
object BacktestRobustness {
    fun analyze(
        periodReturns: List<Double>,
        periodsPerYear: Double,
        benchmarkSharpe: Double = 0.0,
        confidenceLevel: Double = 0.95,
        resamples: Int = 5_000,
        seed: Long = 7L
    ): BacktestRobustnessResult {
        require(periodsPerYear.isFinite() && periodsPerYear > 0.0)
        require(benchmarkSharpe.isFinite())
        val interval = bootstrapMeanReturn(periodReturns, confidenceLevel, resamples, seed)
        val mean = periodReturns.average()
        require(mean.isFinite()) { "mean return overflow" }
        return BacktestRobustnessResult(
            mean,
            interval,
            probabilisticSharpeRatio(periodReturns, periodsPerYear, benchmarkSharpe),
            benchmarkSharpe
        )
    }

    fun bootstrapMeanReturn(
        periodReturns: List<Double>,
        confidenceLevel: Double = 0.95,
        resamples: Int = 5_000,
        seed: Long = 7L
    ): MeanReturnInterval {
        validateReturns(periodReturns)
        require(confidenceLevel > 0.0 && confidenceLevel < 1.0)
        require(resamples >= 1_000)
        val random = Random(seed)
        val samples = DoubleArray(resamples) {
            var total = 0.0
            repeat(periodReturns.size) {
                total += periodReturns[random.nextInt(periodReturns.size)]
            }
            total / periodReturns.size
        }
        require(samples.all { it.isFinite() }) { "bootstrap arithmetic overflow" }
        samples.sort()
        val tail = (1.0 - confidenceLevel) / 2.0
        return MeanReturnInterval(
            quantile(samples, tail),
            quantile(samples, 1.0 - tail),
            confidenceLevel,
            periodReturns.size,
            resamples
        )
    }

    /**
     * Probabilistic Sharpe Ratio (Bailey & López de Prado form).
     * Returns null when sample dispersion or the PSR denominator is undefined.
     */
    fun probabilisticSharpeRatio(
        periodReturns: List<Double>,
        periodsPerYear: Double,
        benchmarkSharpe: Double = 0.0
    ): Double? {
        validateReturns(periodReturns)
        require(periodsPerYear.isFinite() && periodsPerYear > 0.0)
        require(benchmarkSharpe.isFinite())
        if (periodReturns.size < 3) return null
        val mean = periodReturns.average()
        val variance = sampleVariance(periodReturns)
        if (!variance.isFinite() || variance <= 0.0) return null
        val standardDeviation = sqrt(variance)
        val sharpe = mean / standardDeviation * sqrt(periodsPerYear)
        val centered = periodReturns.map { it - mean }
        val m2 = centered.sumOf { it * it } / periodReturns.size
        if (!m2.isFinite() || m2 <= 0.0 || !sharpe.isFinite()) return null
        val skew = centered.sumOf { it * it * it } / periodReturns.size / m2.pow(1.5)
        val kurtosis = centered.sumOf { it * it * it * it } / periodReturns.size / (m2 * m2)
        val denominatorSquared = 1.0 - skew * sharpe +
            ((kurtosis - 1.0) / 4.0) * sharpe * sharpe
        if (!denominatorSquared.isFinite() || denominatorSquared <= 0.0) return null
        val z = (sharpe - benchmarkSharpe) * sqrt(periodReturns.size - 1.0) /
            sqrt(denominatorSquared)
        return normalCdf(z).takeIf { it.isFinite() }?.coerceIn(0.0, 1.0)
    }

    private fun validateReturns(values: List<Double>) {
        require(values.size >= 2)
        require(values.all { it.isFinite() })
    }

    private fun sampleVariance(values: List<Double>): Double {
        val mean = values.average()
        return values.sumOf { (it - mean) * (it - mean) } / (values.size - 1)
    }

    private fun quantile(sorted: DoubleArray, probability: Double): Double {
        val index = probability * (sorted.size - 1)
        val lower = index.toInt()
        val upper = (lower + 1).coerceAtMost(sorted.lastIndex)
        val weight = index - lower
        return sorted[lower] * (1.0 - weight) + sorted[upper] * weight
    }

    // Abramowitz-Stegun approximation to the standard normal CDF.
    private fun normalCdf(value: Double): Double {
        val x = kotlin.math.abs(value) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * x)
        val erf = 1.0 - (((((1.061405429 * t - 1.453152027) * t) +
            1.421413741) * t - 0.284496736) * t + 0.254829592) * t *
            kotlin.math.exp(-x * x)
        return if (value >= 0.0) 0.5 * (1.0 + erf) else 0.5 * (1.0 - erf)
    }
}
/** Applies the robustness diagnostics to realized simulation equity, including fees and slippage. */
fun PortfolioSimulationResult.robustness(
    periodsPerYear: Double,
    benchmarkSharpe: Double = 0.0,
    confidenceLevel: Double = 0.95,
    resamples: Int = 5_000,
    seed: Long = 7L
): BacktestRobustnessResult {
    val returns = equityCurve.points.zipWithNext { previous, current ->
        require(previous.equity > 0.0) { "equity must remain positive for return statistics" }
        current.equity / previous.equity - 1.0
    }
    return BacktestRobustness.analyze(
        periodReturns = returns,
        periodsPerYear = periodsPerYear,
        benchmarkSharpe = benchmarkSharpe,
        confidenceLevel = confidenceLevel,
        resamples = resamples,
        seed = seed
    )
}
