package com.aitradx.trading

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PaperExecutionTest {
    private val execution = PaperExecution(0.001)
    private fun order(side: OrderSide, limit: Double?) =
        PaperOrder("o1", "BTCUSDT", side, 2.0, limit, 100)

    @Test fun buyLimitDoesNotFillAboveLimit() {
        assertNull(execution.fill(order(OrderSide.BUY, 100.0), 101.0, 200))
    }

    @Test fun buyLimitFillsAtOrBelowLimit() {
        assertEquals(99.0, execution.fill(order(OrderSide.BUY, 100.0), 99.0, 200)?.price)
    }

    @Test fun sellLimitDoesNotFillBelowLimit() {
        assertNull(execution.fill(order(OrderSide.SELL, 100.0), 99.0, 200))
    }

    @Test fun sellLimitFillsAtOrAboveLimit() {
        assertEquals(101.0, execution.fill(order(OrderSide.SELL, 100.0), 101.0, 200)?.price)
    }

    @Test fun rejectsFillTimestampBeforeOrderCreation() {
        assertFailsWith<IllegalArgumentException> {
            execution.fill(order(OrderSide.BUY, null), 100.0, 99)
        }
    }

    @Test fun rejectsNotionalOverflow() {
        val hugeOrder = PaperOrder("o2", "BTCUSDT", OrderSide.BUY, 1e308, null, 100)
        assertFailsWith<IllegalArgumentException> {
            execution.fill(hugeOrder, 1e308, 101)
        }
    }

    @Test fun rejectsFeeOverflow() {
        val unsafe = PaperExecution(1e308)
        assertFailsWith<IllegalArgumentException> {
            unsafe.fill(order(OrderSide.BUY, null), 100.0, 101)
        }
    }
}
