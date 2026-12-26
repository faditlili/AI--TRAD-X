package com.aitradx.trading

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class DecimalAccountingTest {
    @Test fun balanceAdditionIsDecimalExact() {
        val balance = AccountBalance("USDT", 0.1, 0.2, 1)
        assertEquals(BigDecimal("0.3"), balance.totalExact)
    }

    @Test fun pnlUsesExactDecimalInputs() {
        val position = ExactPosition(
            "p1", "BTCUSDT", PositionSide.LONG,
            BigDecimal("0.12345678"), BigDecimal("100.123456"), 1
        )
        assertEquals(
            0,
            PnlCalculator.grossExact(position, BigDecimal("101.123456"))
                .compareTo(BigDecimal("0.12345678"))
        )
    }

    @Test fun positionSizingRoundsDownAtRequestedScale() {
        val quantity = PositionSizer.quantityExact(
            BigDecimal("1000"), BigDecimal("1"),
            BigDecimal("100"), BigDecimal("95"), 8
        )
        assertEquals(BigDecimal("2.00000000"), quantity)
    }

    @Test fun feeAndPaperFillUseDecimalArithmetic() {
        val fees = FeeSchedule(0.001, 0.002)
        assertEquals(BigDecimal("1.000"), fees.feeExact(BigDecimal("1000"), isMaker = true))
        val order = ExactPaperOrder(
            "o1", "BTCUSDT", OrderSide.BUY,
            BigDecimal("0.123"), BigDecimal("101"), 10
        )
        val fill = ExactPaperExecution(BigDecimal("0.001"))
            .fill(order, BigDecimal("100.01"), 11)
        assertNotNull(fill)
        assertEquals(BigDecimal("12.30123"), fill.notional)
        assertEquals(BigDecimal("0.01230123"), fill.fee)
    }

    @Test fun fundingPaymentRetainsDecimalAmount() {
        val payment = FundingPayment("BTCUSDT", PositionSide.LONG, 1000.0, 0.0001, 1)
        assertEquals(0, payment.amountExact.compareTo(BigDecimal("-0.10000")))
    }
}
