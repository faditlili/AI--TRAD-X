package com.aitradx.risk

import java.math.BigDecimal
import java.math.RoundingMode

data class RiskPolicy(
    val enabled: Boolean = false,
    val maxRiskPerTradePct: Double = 1.0,
    val maxPortfolioRiskPct: Double = 5.0,
    val maxDailyLossPct: Double = 3.0
) {
    init {
        require(maxRiskPerTradePct.isFinite() && maxRiskPerTradePct in 0.0..100.0)
        require(maxPortfolioRiskPct.isFinite() && maxPortfolioRiskPct in 0.0..100.0)
        require(maxDailyLossPct.isFinite() && maxDailyLossPct in 0.0..100.0)
    }
}

data class RiskRequest(
    val equity: Double,
    val proposedLoss: Double,
    val portfolioRiskPct: Double,
    val dailyLossPct: Double
)

data class RiskDecision(val allowed: Boolean, val reasons: List<String>)

class RiskGate(private val policy: RiskPolicy) {
    fun evaluate(request: RiskRequest): RiskDecision {
        fun reject(reason: String) = RiskDecision(false, listOf(reason))
        if (!policy.enabled) return reject("trading disabled")
        if (!request.equity.isFinite() || request.equity <= 0.0) return reject("invalid equity")
        if (!request.proposedLoss.isFinite() || request.proposedLoss <= 0.0) return reject("invalid proposed loss")
        if (!request.portfolioRiskPct.isFinite() || request.portfolioRiskPct < 0.0) return reject("invalid portfolio risk")
        if (!request.dailyLossPct.isFinite() || request.dailyLossPct < 0.0) return reject("invalid daily loss")

        // Convert only at the legacy API boundary. All threshold arithmetic and
        // comparisons below use decimal values and an explicit rounding policy.
        val equity = BigDecimal.valueOf(request.equity)
        val proposedLoss = BigDecimal.valueOf(request.proposedLoss)
        val portfolioRisk = BigDecimal.valueOf(request.portfolioRiskPct)
        val dailyLoss = BigDecimal.valueOf(request.dailyLossPct)
        val maxTradeRisk = BigDecimal.valueOf(policy.maxRiskPerTradePct)
        val maxPortfolioRisk = BigDecimal.valueOf(policy.maxPortfolioRiskPct)
        val maxDailyLoss = BigDecimal.valueOf(policy.maxDailyLossPct)

        val tradeRiskPct = proposedLoss.multiply(BigDecimal("100"))
            .divide(equity, 34, RoundingMode.HALF_EVEN)
        if (tradeRiskPct > maxTradeRisk) return reject("per-trade limit exceeded")
        if (portfolioRisk.add(tradeRiskPct) > maxPortfolioRisk) return reject("portfolio limit exceeded")
        if (dailyLoss >= maxDailyLoss) return reject("daily loss limit reached")
        return RiskDecision(true, emptyList())
    }
}
