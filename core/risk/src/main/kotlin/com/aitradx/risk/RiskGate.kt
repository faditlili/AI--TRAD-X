package com.aitradx.risk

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
        val tradeRiskPct = request.proposedLoss / request.equity * 100.0
        if (!tradeRiskPct.isFinite() || tradeRiskPct > policy.maxRiskPerTradePct) return reject("per-trade limit exceeded")
        if (request.portfolioRiskPct + tradeRiskPct > policy.maxPortfolioRiskPct) return reject("portfolio limit exceeded")
        if (request.dailyLossPct >= policy.maxDailyLossPct) return reject("daily loss limit reached")
        return RiskDecision(true, emptyList())
    }
}
