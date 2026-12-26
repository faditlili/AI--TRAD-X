package com.aitradx.risk

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExactRiskGateTest {
    @Test fun rejectsOneUnitAbovePerTradeLimit() {
        val gate = ExactRiskGate(ExactRiskPolicy(enabled = true, maxRiskPerTradePct = BigDecimal("1")))
        val result = gate.evaluate(
            ExactRiskRequest(
                equity = BigDecimal("10000"),
                proposedLoss = BigDecimal("100.0000000000000000000001"),
                portfolioRiskPct = BigDecimal.ZERO,
                dailyLossPct = BigDecimal.ZERO
            )
        )
        assertFalse(result.allowed)
        assertTrue(result.reasons.contains("per-trade limit exceeded"))
    }

    @Test fun rejectsPortfolioAndDailyRiskPercentagesOutsideTheirDomain() {
        val gate = ExactRiskGate(ExactRiskPolicy(enabled = true))
        val base = ExactRiskRequest(
            equity = BigDecimal("10000"),
            proposedLoss = BigDecimal("50"),
            portfolioRiskPct = BigDecimal.ZERO,
            dailyLossPct = BigDecimal.ZERO
        )

        assertFalse(gate.evaluate(base.copy(portfolioRiskPct = BigDecimal("-0.01"))).allowed)
        assertFalse(gate.evaluate(base.copy(portfolioRiskPct = BigDecimal("100.01"))).allowed)
        assertFalse(gate.evaluate(base.copy(dailyLossPct = BigDecimal("-0.01"))).allowed)
        assertFalse(gate.evaluate(base.copy(dailyLossPct = BigDecimal("100.01"))).allowed)
    }

    @Test fun rejectsTradeThatWouldReachOrExceedDailyLossLimit() {
        val gate = ExactRiskGate(
            ExactRiskPolicy(enabled = true, maxRiskPerTradePct = BigDecimal("1"), maxDailyLossPct = BigDecimal("3"))
        )
        val base = ExactRiskRequest(
            equity = BigDecimal("10000"),
            proposedLoss = BigDecimal("50"),
            portfolioRiskPct = BigDecimal.ZERO,
            dailyLossPct = BigDecimal.ZERO
        )

        assertFalse(gate.evaluate(base.copy(dailyLossPct = BigDecimal("2.5"))).allowed)
        assertFalse(gate.evaluate(base.copy(dailyLossPct = BigDecimal("2.6"))).allowed)
    }

    @Test fun allowsTradeOnlyWhenCombinedDailyLossRemainsBelowLimit() {
        val gate = ExactRiskGate(
            ExactRiskPolicy(enabled = true, maxRiskPerTradePct = BigDecimal("1"), maxDailyLossPct = BigDecimal("3"))
        )
        val result = gate.evaluate(
            ExactRiskRequest(
                equity = BigDecimal("10000"),
                proposedLoss = BigDecimal("50"),
                portfolioRiskPct = BigDecimal.ZERO,
                dailyLossPct = BigDecimal("2.49")
            )
        )
        assertTrue(result.allowed)
    }

    @Test fun acceptsExactBoundaryWithoutFloatingPointDrift() {
        val gate = ExactRiskGate(ExactRiskPolicy(enabled = true, maxRiskPerTradePct = BigDecimal("1")))
        val result = gate.evaluate(
            ExactRiskRequest(
                equity = BigDecimal("10000"),
                proposedLoss = BigDecimal("100"),
                portfolioRiskPct = BigDecimal.ZERO,
                dailyLossPct = BigDecimal.ZERO
            )
        )
        assertTrue(result.allowed)
    }
}
