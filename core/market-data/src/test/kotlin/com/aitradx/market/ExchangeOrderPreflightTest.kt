package com.aitradx.market

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExchangeOrderPreflightTest {
    private fun n(s: String) = BigDecimal(s)
    private fun snapshot(unverified: Set<String> = emptySet()) = ExchangeInfoSnapshot(
        serverTime = 1_000, fetchedAt = 1_000,
        symbols = mapOf("BTCUSDT" to SymbolTradingRules(
            MarketSymbol("BTCUSDT"), "TRADING", true,
            PriceRule(n("0.01"), n("1000000"), n("0.01")),
            QuantityRule(n("0.001"), n("100"), n("0.001")),
            QuantityRule(n("0.001"), n("50"), n("0.001")),
            null, null, null, null, unverified
        ))
    )
    private val order = OrderRuleRequest(ExchangeOrderSide.BUY, ExchangeOrderType.LIMIT,
        n("0.01"), n("100"), n("100"))

    @Test fun staleRulesFailClosed() {
        val result = ExchangeOrderPreflight.check(snapshot(), "BTCUSDT", order, 10_000, 1_000)
        assertFalse(result.accepted)
    }

    @Test fun paperOrderCanPassCompleteCoreFilters() {
        val result = ExchangeOrderPreflight.check(snapshot(), "BTCUSDT", order, 1_100, 10_000)
        assertTrue(result.accepted, result.violations.joinToString())
    }

    @Test fun liveOrderIsRejectedEvenWhenSymbolFiltersLookCompleteAndCallerOptsIn() {
        val completeSymbolRules = snapshot()
        val result = ExchangeOrderPreflight.check(
            completeSymbolRules, "BTCUSDT", order, 1_100, 10_000,
            ExecutionMode.LIVE, liveExecutionExplicitlyEnabled = true
        )
        assertFalse(result.accepted)
        assertTrue(result.violations.single().contains("live execution is not implemented"))
    }

    @Test fun paperModeRemainsAvailableWhileLiveModeIsLocked() {
        val paper = ExchangeOrderPreflight.check(snapshot(), "BTCUSDT", order, 1_100, 10_000, ExecutionMode.PAPER)
        val live = ExchangeOrderPreflight.check(
            snapshot(), "BTCUSDT", order, 1_100, 10_000,
            ExecutionMode.LIVE, liveExecutionExplicitlyEnabled = true
        )
        assertTrue(paper.accepted, paper.violations.joinToString())
        assertFalse(live.accepted)
    }
}
