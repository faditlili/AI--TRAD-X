package com.aitradx.trading

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PaperOrderDecimalCodecTest {
    @Test
    fun encodesCommonDecimalAmountsWithoutScientificNotation() {
        assertEquals("0.1", PaperOrderDecimalCodec.encode(0.1))
        assertEquals("1.25", PaperOrderDecimalCodec.encode(1.25))
        assertEquals("100000000000000000000", PaperOrderDecimalCodec.encode(1e20))
        assertEquals("0.00000001", PaperOrderDecimalCodec.encode(1e-8))
    }

    @Test
    fun nullableLimitPriceRemainsNull() {
        assertEquals(null, PaperOrderDecimalCodec.encodeNullable(null))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertFailsWith<IllegalArgumentException> { PaperOrderDecimalCodec.encode(0.0) }
        assertFailsWith<IllegalArgumentException> { PaperOrderDecimalCodec.encode(-1.0) }
        assertFailsWith<IllegalArgumentException> { PaperOrderDecimalCodec.encode(Double.NaN) }
        assertFailsWith<IllegalArgumentException> { PaperOrderDecimalCodec.encode(Double.POSITIVE_INFINITY) }
    }
}
