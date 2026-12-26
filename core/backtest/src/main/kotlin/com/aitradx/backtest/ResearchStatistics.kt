package com.aitradx.backtest

import kotlin.math.pow
import kotlin.math.sqrt

data class ResearchStatistics(
    val totalReturnPct: Double,
    val annualizedVolatilityPct: Double,
    val sharpeRatio: Double,
    val maxDrawdownPct: Double,
    val observations: Int
)

/** Descriptive equity-curve statistics; this is not a significance test. */
object ResearchStatisticsCalculator {
    fun calculate(
        curve: EquityCurve,
        periodsPerYear: Double,
        annualRiskFreeRate: Double = 0.0
    ): ResearchStatistics {
        require(periodsPerYear.isFinite() && periodsPerYear > 0.0)
        require(annualRiskFreeRate.isFinite() && annualRiskFreeRate > -1.0)
        require(curve.points.size >= 2)
        require(curve.points.all { it.equity.isFinite() && it.equity > 0.0 })
        val returns = curve.points.zipWithNext { previous, current ->
            current.equity / previous.equity - 1.0
        }
        val mean = returns.average()
        val variance = if (returns.size < 2) 0.0 else
            returns.sumOf { (it - mean) * (it - mean) } / (returns.size - 1)
        val volatility = sqrt(variance)
        val riskFreePerPeriod = (1.0 + annualRiskFreeRate).pow(1.0 / periodsPerYear) - 1.0
        val sharpe = when {
            volatility > 0.0 -> (mean - riskFreePerPeriod) / volatility * sqrt(periodsPerYear)
            mean > riskFreePerPeriod -> Double.POSITIVE_INFINITY
            else -> 0.0
        }
        return ResearchStatistics(
            totalReturnPct = (curve.points.last().equity / curve.points.first().equity - 1.0) * 100.0,
            annualizedVolatilityPct = volatility * sqrt(periodsPerYear) * 100.0,
            sharpeRatio = sharpe,
            maxDrawdownPct = DrawdownCalculator.maxDrawdownPct(curve.points),
            observations = returns.size
        )
    }
}
