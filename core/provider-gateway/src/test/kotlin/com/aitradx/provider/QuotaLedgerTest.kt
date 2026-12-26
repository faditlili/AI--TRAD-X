package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class QuotaLedgerTest {
    @Test
    fun reservesBeforeWorkAndReleasesUnusedCapacityOnSettlement() {
        val ledger = QuotaLedger(QuotaBudget(2, 100, 1_000), "2026-12-26")
        val first = assertNotNull(ledger.reserve("r1", 60, 600))
        assertNull(ledger.reserve("r2", 50, 500))
        assertEquals(QuotaLedger.Settlement.SETTLED, ledger.settle(first, 20, 100))
        val second = assertNotNull(ledger.reserve("r2", 80, 900))
        assertEquals(1, ledger.snapshot().committedRequests)
        assertEquals(80, ledger.snapshot().reservedTokens)
        assertEquals(QuotaLedger.Settlement.SETTLED, ledger.settle(second, 30, 200))
    }

    @Test
    fun rejectsDuplicateAndDoubleSettlement() {
        val ledger = QuotaLedger(QuotaBudget(3, 100, 1_000), "day")
        val ticket = assertNotNull(ledger.reserve("same", 10, 100))
        assertNull(ledger.reserve("same", 10, 100))
        assertEquals(QuotaLedger.Settlement.SETTLED, ledger.settle(ticket, 5, 20))
        assertEquals(QuotaLedger.Settlement.UNKNOWN_RESERVATION, ledger.settle(ticket, 5, 20))
        assertNull(ledger.reserve("same", 1, 1))
    }

    @Test
    fun recordsActualOverrunAndBlocksFurtherReservations() {
        val ledger = QuotaLedger(QuotaBudget(5, 100, 1_000), "day")
        val ticket = assertNotNull(ledger.reserve("r1", 10, 100))
        assertEquals(QuotaLedger.Settlement.SETTLED_OVER_BUDGET, ledger.settle(ticket, 120, 150))
        assertNull(ledger.reserve("r2", 1, 1))
        assertEquals(120, ledger.snapshot().committedTokens)
    }

    @Test
    fun rejectsForeignDayReservation() {
        val ledger = QuotaLedger(QuotaBudget(2, 100, 100), "today")
        val ticket = QuotaLedger.Reservation("r1", "yesterday", 1, 1)
        assertEquals(QuotaLedger.Settlement.UNKNOWN_RESERVATION, ledger.settle(ticket, 1, 1))
    }

    @Test
    fun releasesOnlyKnownUnsubmittedReservation() {
        val ledger = QuotaLedger(QuotaBudget(1, 10, 100), "day")
        val ticket = assertNotNull(ledger.reserve("r1", 10, 100))
        assertTrue(ledger.releaseBeforeSubmission(ticket))
        assertEquals(0, ledger.snapshot().pendingRequests)
        assertNotNull(ledger.reserve("r2", 10, 100))
        assertTrue(!ledger.releaseBeforeSubmission(ticket))
    }

    @Test
    fun handlesActualUsageOverflowWithoutWrappingQuotaComparison() {
        val ledger = QuotaLedger(QuotaBudget(3, Long.MAX_VALUE, Long.MAX_VALUE), "day")
        val ticket = assertNotNull(ledger.reserve("r1", 1, 1))
        assertNotNull(ledger.reserve("r2", 1, 1))
        assertEquals(QuotaLedger.Settlement.SETTLED_OVER_BUDGET,
            ledger.settle(ticket, Long.MAX_VALUE, Long.MAX_VALUE))
    }

    @Test
    fun concurrentReservationsNeverExceedRequestLimit() {
        val ledger = QuotaLedger(QuotaBudget(1, 100, 100), "day")
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val done = CountDownLatch(32)
        val accepted = java.util.concurrent.atomic.AtomicInteger()
        repeat(32) { index ->
            pool.execute {
                start.await()
                if (ledger.reserve("r$index", 1, 1) != null) accepted.incrementAndGet()
                done.countDown()
            }
        }
        start.countDown()
        done.await()
        pool.shutdownNow()
        assertEquals(1, accepted.get())
        assertTrue(ledger.snapshot().pendingRequests <= 1)
    }
}
