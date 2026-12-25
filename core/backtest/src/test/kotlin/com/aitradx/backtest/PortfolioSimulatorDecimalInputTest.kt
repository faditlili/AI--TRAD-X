package com.aitradx.backtest

import com.aitradx.market.Candle
import com.aitradx.strategy.Direction
import com.aitradx.strategy.Strategy
import com.aitradx.strategy.StrategyContext
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortfolioSimulatorDecimalInputTest {
    private class BuyOnly : Strategy {
        override fun evaluate(context: StrategyContext) = com.aitradx.strategy.StrategyEvaluation(
            "buy-only", context.symbol, Direction.LONG_BIAS, 1.0, listOf("test")
        )
    }

    @Test fun consumesOriginalWirePriceAndExactConfigStrings() {
        val first = Candle(
            "BTCUSDT", "1m", 0, 59_999,
            0.12345678912345678, 0.12345678912345678,
            0.12345678912345678, 0.12345678912345678,
            1.0, true, "binance"
        )
        val second = first.copy(
            openTime = 60_000, closeTime = 119_999,
            openDecimal = "0.123456789123456789",
            highDecimal = "0.123456789123456790",
            lowDecimal = "0.123456789123456788",
            closeDecimal = "0.123456789123456789",
            volumeDecimal = "1.000000000000000001"
        )
        val result = PortfolioSimulator().run(
            listOf(first, second),
            BuyOnly(),
            PortfolioSimulationConfig(
                initialCapital = 1.0,
                feeRate = 0.0,
                slippageBps = 0.0,
                quantityScale = 18,
                initialCapitalDecimal = "1.000000000000000001",
                feeRateDecimal = "0",
                slippageBpsDecimal = "0"
            )
        )
        assertEquals(BigDecimal("0.123456789123456789"), result.openPositionEntryPriceExact)
        assertEquals(0, result.finalEquityExact.compareTo(BigDecimal("1.000000000000000001")) )
        assertTrue(result.openPositionQuantityExact > BigDecimal.ZERO)
    }
}
