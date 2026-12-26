package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TokenUsageTest {
    @Test
    fun totalsInputAndOutputTokens() {
        assertEquals(30L, TokenUsage(10, 20, 0).totalTokens)
    }

    @Test
    fun rejectsOverflowInsteadOfWrappingTokenTotal() {
        assertFailsWith<ArithmeticException> {
            TokenUsage(Long.MAX_VALUE, 1, 0).totalTokens
        }
    }
}
