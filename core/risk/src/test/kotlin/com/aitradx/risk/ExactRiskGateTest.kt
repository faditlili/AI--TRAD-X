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
