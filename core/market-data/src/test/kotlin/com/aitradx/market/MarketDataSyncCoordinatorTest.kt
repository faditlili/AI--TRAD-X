package com.aitradx.market

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MarketDataSyncCoordinatorTest {
    private val symbol = MarketSymbol("BTCUSDT")
    private val interval = CandleInterval.M1

    private class MemoryPersistence : MarketDataSyncPersistence {
        val candles = mutableListOf<Candle>()
        var checkpoint: MarketDataCheckpoint? = null
        var failNextCommit = false

        override suspend fun loadCheckpoint(symbol: MarketSymbol, interval: CandleInterval) =
            checkpoint?.takeIf { it.symbol == symbol && it.interval == interval }

        override suspend fun commitPage(candles: List<Candle>, checkpoint: MarketDataCheckpoint) {
            require(CandleSeriesValidator.validateClosedSeries(candles) == null)
            require(candles.all { it.symbol == checkpoint.symbol.value && it.interval == checkpoint.interval.wireValue })
            require(candles.last().openTime == checkpoint.lastClosedOpenTime)
            if (failNextCommit) {
                failNextCommit = false
                throw IllegalStateException("simulated durable transaction failure")
            }
            val nextCandles = this.candles.toMutableList()
            candles.forEach { candle ->
                nextCandles.removeAll { it.symbol == candle.symbol && it.interval == candle.interval && it.openTime == candle.openTime }
                nextCandles += candle
            }
            this.candles.clear()
            this.candles.addAll(nextCandles)
            this.checkpoint = checkpoint
        }
    }

    private fun candle(open: Long) = Candle(
        symbol.value, interval.wireValue, open, open + interval.durationMillis - 1,
        10.0, 11.0, 9.0, 10.0, 1.0, true, "test"
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return checkNotNull(outcome) { "test coroutine unexpectedly suspended" }.getOrThrow()
    }

    @Test fun persistsClosedContiguousPagesAndAdvancesCheckpointAfterEachPage() = runSuspend {
        val persistence = MemoryPersistence()
        val source = ClosedCandlePageSource { _, i, start, end, limit ->
            generateSequence(start) { it + i.durationMillis }.takeWhile { it <= end && it < 4 * i.durationMillis }
                .take(limit).map(::candle).toList()
        }
        val result = MarketDataSyncCoordinator(source, persistence, { 1234L }, 2)
            .synchronize(symbol, interval, 0L, 4 * interval.durationMillis)
        assertEquals(4, result.candlesPersisted)
        assertEquals(2, result.pagesPersisted)
        assertEquals(3 * interval.durationMillis, persistence.checkpoint?.lastClosedOpenTime)
        assertEquals(4, persistence.candles.size)
    }

    @Test fun doesNotCommitWhenPageContainsGap() = runSuspend {
        val persistence = MemoryPersistence()
        val source = ClosedCandlePageSource { _, _, start, _, _ ->
            listOf(candle(start), candle(start + 2 * interval.durationMillis))
        }
        val coordinator = MarketDataSyncCoordinator(source, persistence, { 1234L }, 3)
        assertFailsWith<IllegalArgumentException> {
            coordinator.synchronize(symbol, interval, 0L, 3 * interval.durationMillis)
        }
        assertNull(persistence.checkpoint)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun resumesFromLastAtomicallyCommittedCandle() = runSuspend {
        val persistence = MemoryPersistence()
        persistence.checkpoint = MarketDataCheckpoint(symbol, interval, interval.durationMillis, 10L)
        val requestedStarts = mutableListOf<Long>()
        val source = ClosedCandlePageSource { _, i, start, end, limit ->
            requestedStarts += start
            generateSequence(start) { it + i.durationMillis }.takeWhile { it <= end }.take(limit).map(::candle).toList()
        }
        val result = MarketDataSyncCoordinator(source, persistence, { 2000L }, 2)
            .synchronize(symbol, interval, 0L, 4 * interval.durationMillis)
        assertEquals(listOf(2 * interval.durationMillis), requestedStarts)
        assertEquals(2, result.candlesPersisted)
        assertEquals(3 * interval.durationMillis, persistence.checkpoint?.lastClosedOpenTime)
    }


    @Test fun rejectsUnalignedSyncWindowBeforeFetchingOrPersisting() = runSuspend {
        val persistence = MemoryPersistence()
        var fetchCalls = 0
        val source = ClosedCandlePageSource { _, _, _, _, _ ->
            fetchCalls++
            emptyList()
        }
        val coordinator = MarketDataSyncCoordinator(source, persistence, { 1234L })
        assertFailsWith<IllegalArgumentException> {
            coordinator.synchronize(symbol, interval, 1L, 2 * interval.durationMillis)
        }
        assertFailsWith<IllegalArgumentException> {
            coordinator.synchronize(symbol, interval, 0L, 2 * interval.durationMillis + 1L)
        }
        assertEquals(0, fetchCalls)
        assertNull(persistence.checkpoint)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun rejectsMisalignedPersistedCheckpointBeforeFetching() = runSuspend {
        val persistence = MemoryPersistence().apply {
            checkpoint = MarketDataCheckpoint(symbol, interval, 1L, 10L)
        }
        var fetchCalls = 0
        val source = ClosedCandlePageSource { _, _, _, _, _ ->
            fetchCalls++
            emptyList()
        }
        val coordinator = MarketDataSyncCoordinator(source, persistence, { 1234L })
        assertFailsWith<IllegalArgumentException> {
            coordinator.synchronize(symbol, interval, 0L, 3 * interval.durationMillis)
        }
        assertEquals(0, fetchCalls)
    }


    @Test fun acceptsExchangeAnchoredThreeDayAndWeeklyWindows() = runSuspend {
        listOf(CandleInterval.D3, CandleInterval.W1).forEach { anchoredInterval ->
            val start = anchoredInterval.alignmentOffsetMillis
            val end = start + anchoredInterval.durationMillis
            val anchoredCandle = Candle(
                symbol.value, anchoredInterval.wireValue, start, end - 1L,
                10.0, 11.0, 9.0, 10.0, 1.0, true, "test"
            )
            val persistence = MemoryPersistence()
            val source = ClosedCandlePageSource { _, _, _, _, _ -> listOf(anchoredCandle) }
            val result = MarketDataSyncCoordinator(source, persistence, { 1234L })
                .synchronize(symbol, anchoredInterval, start, end)
            assertEquals(1, result.candlesPersisted)
            assertEquals(start, persistence.checkpoint?.lastClosedOpenTime)
        }
    }

    @Test fun failedCommitDoesNotAdvanceCheckpointOrExposePartialCandles() = runSuspend {
        val persistence = MemoryPersistence().apply { failNextCommit = true }
        val source = ClosedCandlePageSource { _, _, start, _, _ -> listOf(candle(start)) }
        val coordinator = MarketDataSyncCoordinator(source, persistence, { 1234L }, 1)
        assertFailsWith<IllegalStateException> {
            coordinator.synchronize(symbol, interval, 0L, interval.durationMillis)
        }
        assertNull(persistence.checkpoint)
        assertEquals(0, persistence.candles.size)
    }
}
