package com.aitradx.market

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExchangeOrderValidatorTest {
    private fun n(s: String) = BigDecimal(s)
    private fun rules() = SymbolTradingRules(
        symbol = MarketSymbol("BTCUSDT"),
        status = "TRADING",
        spotTradingAllowed = true,
        price = PriceRule(n("0.01"), n("1000000"), n("0.01")),
        lotSize = QuantityRule(n("0.0001"), n("100"), n("0.0001")),
        marketLotSize = QuantityRule(n("0.0001"), n("50"), n("0.0001")),
        minNotional = NotionalRule(n("5"), null, true, false),
        notional = null,
        percentPrice = PercentPriceRule(n("0.8"), n("1.2")),
        percentPriceBySide = null
    )

    @Test fun acceptsAlignedLimitWithinPriceAndNotionalFilters() {
        val result = ExchangeOrderValidator.validate(rules(), OrderRuleRequest(
            ExchangeOrderSide.BUY, ExchangeOrderType.LIMIT, n("0.001"),
            price = n("50000.00"), referencePrice = n("50000")
        ))
        assertTrue(result.accepted, result.violations.joinToString())
    }

    @Test fun rejectsTickStepAndNotionalViolations() {
        val result = ExchangeOrderValidator.validate(rules(), OrderRuleRequest(
            ExchangeOrderSide.BUY, ExchangeOrderType.LIMIT, n("0.00015"),
            price = n("50000.001"), referencePrice = n("50000")
        ))
        assertFalse(result.accepted)
        assertTrue(result.violations.any { it.contains("tick size") })
        assertTrue(result.violations.any { it.contains("step size") })
    }

    @Test fun marketOrderUsesMarketLotAndReferencePrice() {
        val result = ExchangeOrderValidator.validate(rules(), OrderRuleRequest(
            ExchangeOrderSide.SELL, ExchangeOrderType.MARKET, n("0.001"),
            referencePrice = n("50000")
        ))
        assertTrue(result.accepted, result.violations.joinToString())
    }

    @Test fun marketNotionalRequiresReferenceWhenFilterApplies() {
        val result = ExchangeOrderValidator.validate(rules(), OrderRuleRequest(
            ExchangeOrderSide.BUY, ExchangeOrderType.MARKET, n("0.001")
        ))
        assertFalse(result.accepted)
        assertTrue(result.violations.any { it.contains("reference price") })
    }

    @Test fun bySidePercentFilterUsesBidAndAskMultipliers() {
        val bySide = rules().copy(percentPriceBySide = PercentPriceBySideRule(
            n("0.9"), n("1.1"), n("0.8"), n("1.2")
        ))
        val buy = ExchangeOrderValidator.validate(bySide, OrderRuleRequest(
            ExchangeOrderSide.BUY, ExchangeOrderType.LIMIT, n("0.01"),
            price = n("56000"), referencePrice = n("50000")
        ))
        assertFalse(buy.accepted)
        val sell = ExchangeOrderValidator.validate(bySide, OrderRuleRequest(
            ExchangeOrderSide.SELL, ExchangeOrderType.LIMIT, n("0.01"),
            price = n("56000"), referencePrice = n("50000")
        ))
        assertTrue(sell.accepted)
    }

    @Test fun priceAndQuantitySnappingUsesExactDecimalArithmetic() {
        assertEquals(n("100.12"), ExchangeOrderValidator.snapPrice(n("100.129"), n("0.01"), RoundingMode.DOWN))
        assertEquals(n("0.123"), ExchangeOrderValidator.snapQuantityDown(n("0.1239"), n("0.001")))
    }
}
