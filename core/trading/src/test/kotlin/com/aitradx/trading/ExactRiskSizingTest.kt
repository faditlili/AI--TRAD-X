package com.aitradx.trading

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExactRiskSizingTest {
    private fun n(s: String) = BigDecimal(s)

    @Test fun includesFeesSlippageAndExposureCap() {
        val result = ExactRiskSizing.calculate(ExactSizingRequest(
            equity = n("10000"), riskPercent = n("1"), entry = n("100"),
            stop = n("95"), quantityStep = n("0.01"), maximumNotional = n("5000"),
            feeRatePerSide = n("0.001"), slippageBpsPerSide = n("5")
        ))
        assertNotNull(result)
        assertTrue(result.estimatedCashRisk <= result.riskBudget)
        assertTrue(result.estimatedNotional <= n("5000"))
    }

    @Test fun invalidOrImpossibleSizingFailsClosed() {
        assertNull(ExactRiskSizing.calculate(ExactSizingRequest(
            n("1000"), n("1"), n("100"), n("100"), n("0.01"), n("10000")
        )))
    }
}
