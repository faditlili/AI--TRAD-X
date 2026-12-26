package com.aitradx.trading

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdaptiveExitPlanFactoryTest {
    private fun n(s: String) = BigDecimal(s)

    @Test fun longPlanUsesStructuralStopAndDistantStagedTargets() {
        val position = ExactPosition("long", "BTCUSDT", PositionSide.LONG, n("0.5"), n("100"), 1)
        val plan = AdaptiveExitPlanFactory.create(position, n("2"), n("95"), n("0.1"), n("0.001"), feeRatePerSide = n("0.001"), slippageBpsPerSide = n("5"))
        assertNotNull(plan)
        assertTrue(plan.initialStop < n("96.4"))
        assertTrue(plan.breakEvenStopPrice!! > position.entryPrice)
        assertEquals(3, plan.targets.size)
        assertTrue(plan.targets[0].price < plan.targets[1].price)
        assertTrue(plan.targets[1].price < plan.targets[2].price)
        assertEquals(n("80"), plan.targets.fold(BigDecimal.ZERO) { a, t -> a.add(t.closePercent) })
    }

    @Test fun shortPlanMirrorsStopAndTargets() {
        val position = ExactPosition("short", "BTCUSDT", PositionSide.SHORT, n("0.5"), n("100"), 1)
        val plan = AdaptiveExitPlanFactory.create(position, n("2"), n("104"), n("0.1"), n("0.001"), feeRatePerSide = n("0.001"), slippageBpsPerSide = n("5"))
        assertNotNull(plan)
        assertTrue(plan.initialStop > n("103.6"))
        assertTrue(plan.breakEvenStopPrice!! < position.entryPrice)
        assertTrue(plan.targets[0].price > plan.targets[1].price)
        assertTrue(plan.targets[1].price > plan.targets[2].price)
    }

    @Test fun tickRoundingDoesNotWidenInitialRiskAndKeepsTargetsAtConfiguredR() {
        val long = ExactPosition("long-tick", "BTCUSDT", PositionSide.LONG, n("1"), n("100"), 1)
        val longPlan = AdaptiveExitPlanFactory.create(long, n("1"), null, n("1"), n("0.001"))
        assertNotNull(longPlan)
        assertEquals(n("99"), longPlan.initialStop)
        assertTrue(long.entryPrice.subtract(longPlan.initialStop) <= n("1.8"))
        assertEquals(n("102"), longPlan.targets.first().price)

        val short = ExactPosition("short-tick", "BTCUSDT", PositionSide.SHORT, n("1"), n("100"), 1)
        val shortPlan = AdaptiveExitPlanFactory.create(short, n("1"), null, n("1"), n("0.001"))
        assertNotNull(shortPlan)
        assertEquals(n("101"), shortPlan.initialStop)
        assertTrue(shortPlan.initialStop.subtract(short.entryPrice) <= n("1.8"))
        assertEquals(n("98"), shortPlan.targets.first().price)
    }

    @Test fun invalidTickOrNonPositiveTargetsFailClosed() {
        val position = ExactPosition("short", "BTCUSDT", PositionSide.SHORT, n("1"), n("1"), 1)
        assertNull(AdaptiveExitPlanFactory.create(position, n("1"), null, n("0.01"), n("0.001")))
        assertNull(AdaptiveExitPlanFactory.create(position, n("1"), null, n("0"), n("0.001")))
    }
}
