package com.aitradx.trading

import java.math.BigDecimal
import java.math.RoundingMode

data class ExactSizingRequest(
    val equity: BigDecimal,
    val riskPercent: BigDecimal,
    val entry: BigDecimal,
    val stop: BigDecimal,
    val quantityStep: BigDecimal,
    val maximumNotional: BigDecimal,
    val feeRatePerSide: BigDecimal = BigDecimal.ZERO,
    val slippageBpsPerSide: BigDecimal = BigDecimal.ZERO
)

data class ExactSizingResult(
    val quantity: BigDecimal,
    val estimatedCashRisk: BigDecimal,
    val estimatedNotional: BigDecimal,
    val riskBudget: BigDecimal
)

object ExactRiskSizing {
    fun calculate(request: ExactSizingRequest): ExactSizingResult? {
        val r = request
        if (r.equity <= BigDecimal.ZERO || r.riskPercent <= BigDecimal.ZERO ||
            r.riskPercent > BigDecimal("100") || r.entry <= BigDecimal.ZERO ||
            r.stop <= BigDecimal.ZERO || r.entry.compareTo(r.stop) == 0 ||
            r.quantityStep <= BigDecimal.ZERO || r.maximumNotional <= BigDecimal.ZERO ||
            r.feeRatePerSide < BigDecimal.ZERO || r.feeRatePerSide >= BigDecimal.ONE ||
            r.slippageBpsPerSide < BigDecimal.ZERO || r.slippageBpsPerSide > BigDecimal("10000")
        ) return null

        val budget = r.equity.multiply(r.riskPercent).divide(BigDecimal("100"), 34, RoundingMode.DOWN)
        val slippageRate = r.slippageBpsPerSide.divide(BigDecimal("10000"), 34, RoundingMode.UP)
        val entryCostRate = r.feeRatePerSide.add(slippageRate)
        val exitCostRate = entryCostRate
        val priceRisk = r.entry.subtract(r.stop).abs()
        val roundTripCosts = r.entry.multiply(entryCostRate).add(r.stop.multiply(exitCostRate))
        val riskPerUnit = priceRisk.add(roundTripCosts)
        if (riskPerUnit <= BigDecimal.ZERO) return null

        val byRisk = budget.divide(riskPerUnit, 34, RoundingMode.DOWN)
        val byExposure = r.maximumNotional.divide(r.entry, 34, RoundingMode.DOWN)
        val rawQuantity = minOf(byRisk, byExposure)
        val quantity = rawQuantity.divide(r.quantityStep, 0, RoundingMode.DOWN).multiply(r.quantityStep)
        if (quantity <= BigDecimal.ZERO) return null
        val estimatedRisk = quantity.multiply(riskPerUnit)
        val notional = quantity.multiply(r.entry)
        if (estimatedRisk > budget || notional > r.maximumNotional) return null
        return ExactSizingResult(quantity, estimatedRisk, notional, budget)
    }
}
