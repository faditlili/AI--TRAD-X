package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class QuotaBudgetTest {
    @Test
    fun allowsUsageWithinConfiguredLimits() {
        assertTrue(QuotaBudget(10, 1_000, 500).permits(9, 1_000, 500))
    }

    @Test
    fun rejectsExhaustedRequestLimitAndOverBudgetUsage() {
        val budget = QuotaBudget(10, 1_000, 500)
        assertFalse(budget.permits(10, 0, 0))
        assertFalse(budget.permits(0, 1_001, 0))
        assertFalse(budget.permits(0, 0, 501))
    }

    @Test
    fun rejectsNegativeUsageCounters() {
        val budget = QuotaBudget(10, 1_000, 500)
        assertFailsWith<IllegalArgumentException> { budget.permits(-1, 0, 0) }
        assertFailsWith<IllegalArgumentException> { budget.permits(0, -1, 0) }
        assertFailsWith<IllegalArgumentException> { budget.permits(0, 0, -1) }
    }
}
