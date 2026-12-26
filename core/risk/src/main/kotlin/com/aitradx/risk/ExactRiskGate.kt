package com.aitradx.risk

import java.math.BigDecimal
import java.math.RoundingMode

data class ExactRiskPolicy(
    val enabled: Boolean = false,
    val maxRiskPerTradePct: BigDecimal = BigDecimal("1.0"),
    val maxPortfolioRiskPct: BigDecimal = BigDecimal("5.0"),
    val maxDailyLossPct: BigDecimal = BigDecimal("3.0")
) {
    init {
        require(maxRiskPerTradePct >= BigDecimal.ZERO && maxRiskPerTradePct <= BigDecimal("100"))
        require(maxPortfolioRiskPct >= BigDecimal.ZERO && maxPortfolioRiskPct <= BigDecimal("100"))
        require(maxDailyLossPct >= BigDecimal.ZERO && maxDailyLossPct <= BigDecimal("100"))
    }
}

data class ExactRiskRequest(
    val equity: BigDecimal,
    val proposedLoss: BigDecimal,
    val portfolioRiskPct: BigDecimal,
    val dailyLossPct: BigDecimal
)

data class ExactRiskDecision(val allowed: Boolean, val reasons: List<String>, val tradeRiskPct: BigDecimal?)

class ExactRiskGate(private val policy: ExactRiskPolicy) {
    fun evaluate(request: ExactRiskRequest): ExactRiskDecision {
        fun reject(reason: String) = ExactRiskDecision(false, listOf(reason), null)
        if (!policy.enabled) return reject("trading disabled")
        if (request.equity <= BigDecimal.ZERO) return reject("invalid equity")
        if (request.proposedLoss <= BigDecimal.ZERO) return reject("invalid proposed loss")
        if (request.portfolioRiskPct < BigDecimal.ZERO || request.portfolioRiskPct > BigDecimal("100")) {
            return reject("invalid portfolio risk")
        }
        if (request.dailyLossPct < BigDecimal.ZERO || request.dailyLossPct > BigDecimal("100")) {
            return reject("invalid daily loss")
        }

        val tradeRiskPct = request.proposedLoss.multiply(BigDecimal("100"))
            .divide(request.equity, 34, RoundingMode.CEILING)
        if (tradeRiskPct > policy.maxRiskPerTradePct) {
            return ExactRiskDecision(false, listOf("per-trade limit exceeded"), tradeRiskPct)
        }
        if (request.portfolioRiskPct.add(tradeRiskPct) > policy.maxPortfolioRiskPct) {
            return ExactRiskDecision(false, listOf("portfolio limit exceeded"), tradeRiskPct)
        }
        if (request.dailyLossPct.add(tradeRiskPct) >= policy.maxDailyLossPct) {
            return ExactRiskDecision(false, listOf("daily loss limit reached after proposed trade"), tradeRiskPct)
        }
        return ExactRiskDecision(true, emptyList(), tradeRiskPct)
    }
}
