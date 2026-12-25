package com.aitradx.trading

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TradeProtectionTest {
    private fun n(value: String) = BigDecimal(value)
    private fun assertDecimalEquals(expected: BigDecimal, actual: BigDecimal) {
        assertTrue(expected.compareTo(actual) == 0, "Expected $expected but was $actual")
    }
    private fun longPlan() = TradeProtectionPlan(
        position = ExactPosition("p1", "BTCUSDT", PositionSide.LONG, n("1.000"), n("100"), 1),
        initialStop = n("95"),
        targets = listOf(ProfitTarget(n("105"), n("25")), ProfitTarget(n("110"), n("25")), ProfitTarget(n("120"), n("50"))),
        trailingAtrMultiple = n("2"),
        quantityStep = n("0.001")
    )

    @Test fun stopWinsWhenStopAndTargetAreTouchedInSameCandle() {
        val state = TradeProtectionState(longPlan())
        val update = TradeProtectionEngine.update(state, n("106"), n("94"), n("100"), n("1"))
        assertTrue(update.state.closed)
        assertEquals(ProtectionEventType.STOP_LOSS, update.events.single().type)
        assertEquals(n("1.000"), update.events.single().quantity)
    }

    @Test fun partialTargetsReducePositionAndNeverOverClose() {
        val first = TradeProtectionEngine.update(TradeProtectionState(longPlan()), n("106"), n("99"), n("104"), n("1"))
        assertDecimalEquals(n("0.750"), first.state.remainingQuantity)
        assertEquals(1, first.state.nextTargetIndex)
        assertDecimalEquals(n("0.250"), first.events.single { it.type == ProtectionEventType.PARTIAL_TAKE_PROFIT }.quantity)

        val second = TradeProtectionEngine.update(first.state, n("111"), n("105"), n("109"), n("1"))
        assertDecimalEquals(n("0.500"), second.state.remainingQuantity)
        assertEquals(2, second.state.nextTargetIndex)
    }

    @Test fun tightenedStopWinsWhenLaterCandleAlsoTouchesNextTarget() {
        val first = TradeProtectionEngine.update(TradeProtectionState(longPlan()), n("106"), n("99"), n("104"), n("1"))
        assertDecimalEquals(n("104"), first.state.activeStop)
        val second = TradeProtectionEngine.update(first.state, n("111"), n("104"), n("109"), n("1"))
        assertTrue(second.state.closed)
        assertDecimalEquals(n("0"), second.state.remainingQuantity)
        assertEquals(ProtectionEventType.TRAILING_STOP, second.events.single().type)
    }

    @Test fun breakEvenAndTrailingStopsOnlyTightenForLong() {
        val initial = TradeProtectionState(longPlan())
        val update = TradeProtectionEngine.update(initial, n("106"), n("100"), n("104"), n("1"))
        assertTrue(update.state.breakEvenActivated)
        assertTrue(update.state.activeStop >= n("100"))
        val next = TradeProtectionEngine.update(update.state, n("108"), n("103"), n("107"), n("1"))
        assertTrue(next.state.activeStop >= update.state.activeStop)
    }

    @Test fun shortStopOnlyMovesDownAndProfitTargetsAreBelowEntry() {
        val plan = TradeProtectionPlan(
            ExactPosition("p2", "ETHUSDT", PositionSide.SHORT, n("2"), n("100"), 1),
            n("105"),
            listOf(ProfitTarget(n("95"), n("50")), ProfitTarget(n("90"), n("50"))),
            trailingAtrMultiple = n("1"),
            quantityStep = n("0.01")
        )
        val update = TradeProtectionEngine.update(TradeProtectionState(plan), n("99"), n("94"), n("95"), n("1"))
        assertDecimalEquals(n("1"), update.state.remainingQuantity)
        assertTrue(update.state.activeStop <= n("100"))
    }

    @Test fun trailingStopUsesBestFavorableExtremeAndNeverLoosens() {
        val state = TradeProtectionState(longPlan())
        val first = TradeProtectionEngine.update(state, n("110"), n("101"), n("105"), n("2"))
        assertDecimalEquals(n("110"), first.state.bestPriceSinceEntry)
        assertTrue(first.state.activeStop >= n("106"))
        val second = TradeProtectionEngine.update(first.state, n("109"), n("104"), n("105"), n("2"))
        assertTrue(second.state.activeStop >= first.state.activeStop)
    }

    @Test fun adverseGapFillsAtWorseOpeningPriceRatherThanIdealStop() {
        val state = TradeProtectionState(longPlan())
        val update = TradeProtectionEngine.update(state, n("98"), n("90"), n("92"), open = n("92"))
        assertEquals(n("92"), update.events.single().price)
        assertTrue(update.state.closed)
    }

    @Test fun targetPercentagesCannotExceedWholePosition() {
        val invalid = runCatching {
            TradeProtectionPlan(
                ExactPosition("p3", "BTCUSDT", PositionSide.LONG, n("1"), n("100"), 1),
                n("95"),
                listOf(ProfitTarget(n("105"), n("60")), ProfitTarget(n("110"), n("50")))
            )
        }
        assertTrue(invalid.isFailure)
    }

    @Test fun completedPositionIgnoresLaterUpdates() {
        val closed = TradeProtectionState(longPlan(), remainingQuantity = n("0"), nextTargetIndex = 3, closed = true)
        val update = TradeProtectionEngine.update(closed, n("130"), n("120"), n("125"))
        assertTrue(update.events.isEmpty())
        assertTrue(update.state.closed)
    }
}
