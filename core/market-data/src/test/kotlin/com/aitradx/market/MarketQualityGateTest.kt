package com.aitradx.market

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MarketQualityGateTest {
    private fun book(bid: Double = 100.0, ask: Double = 100.05, time: Long = 10_000) =
        OrderBookSnapshot(
            MarketSymbol("BTCUSDT"), time,
            listOf(OrderBookLevel(bid, 100.0), OrderBookLevel(bid - 0.01, 100.0)),
            listOf(OrderBookLevel(ask, 100.0), OrderBookLevel(ask + 0.01, 100.0)),
            "test"
        )

    private val policy = MarketQualityPolicy(
        maximumBookAgeMillis = 2_000,
        maximumSpreadBps = BigDecimal("10"),
        minimumBidDepthQuote = BigDecimal("10000"),
        minimumAskDepthQuote = BigDecimal("10000"),
        depthLevels = 5,
        depthBandBps = BigDecimal("50")
    )

    @Test fun acceptsFreshTightAndDeepBook() {
        val result = MarketQualityGate.evaluate(book(), 10_500, policy)
        assertTrue(result.tradable, result.reasons.joinToString())
        assertNotNull(result.spreadBps)
    }

    @Test fun rejectsStaleBook() {
        val result = MarketQualityGate.evaluate(book(), 20_000, policy)
        assertFalse(result.tradable)
        assertTrue(result.reasons.any { it.contains("stale") })
    }

    @Test fun rejectsWideSpread() {
        val result = MarketQualityGate.evaluate(book(100.0, 100.5), 10_500, policy)
        assertFalse(result.tradable)
        assertTrue(result.reasons.any { it.contains("spread") })
    }

    @Test fun rejectsCrossedBook() {
        val result = MarketQualityGate.evaluate(book(101.0, 100.0), 10_500, policy)
        assertFalse(result.tradable)
        assertTrue(result.reasons.any { it.contains("crossed") })
    }

    @Test fun rejectsThinLiquidity() {
        val thin = OrderBookSnapshot(
            MarketSymbol("BTCUSDT"), 10_000,
            listOf(OrderBookLevel(100.0, 0.01)),
            listOf(OrderBookLevel(100.05, 0.01)),
            "test"
        )
        val result = MarketQualityGate.evaluate(thin, 10_500, policy)
        assertFalse(result.tradable)
        assertTrue(result.reasons.any { it.contains("depth") })
    }
}
