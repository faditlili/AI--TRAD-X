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
    private class MemoryStore : HistoricalCandleStore {
        val candles = mutableListOf<Candle>()
        override suspend fun read(symbol: MarketSymbol, interval: CandleInterval, fromInclusive: Long, toExclusive: Long) =
            candles.filter { it.symbol == symbol.value && it.interval == interval.wireValue && it.openTime in fromInclusive until toExclusive }
        override suspend fun appendValidated(candles: List<Candle>) {
            require(CandleSeriesValidator.validateClosedSeries(candles) == null)
            candles.forEach { candle ->
                this.candles.removeAll { it.symbol == candle.symbol && it.interval == candle.interval && it.openTime == candle.openTime }
                this.candles += candle
            }
        }
    }
    private class MemoryCheckpoints : MarketDataCheckpointStore {
        var value: MarketDataCheckpoint? = null
        override suspend fun load(symbol: MarketSymbol, interval: CandleInterval) = value?.takeIf { it.symbol == symbol && it.interval == interval }
        override suspend fun save(checkpoint: MarketDataCheckpoint) { value = checkpoint }
    }
    private fun candle(open: Long) = Candle(symbol.value, interval.wireValue, open, open + interval.durationMillis - 1,
        10.0, 11.0, 9.0, 10.0, 1.0, true, "test")
    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return checkNotNull(outcome) { "test coroutine unexpectedly suspended" }.getOrThrow()
    }

    @Test fun persistsClosedContiguousPagesAndAdvancesCheckpointAfterEachPage() = runSuspend {
        val store = MemoryStore()
        val checkpoints = MemoryCheckpoints()
        val source = ClosedCandlePageSource { _, i, start, end, limit ->
            generateSequence(start) { it + i.durationMillis }.takeWhile { it <= end && it < 4 * i.durationMillis }
                .take(limit).map(::candle).toList()
        }
        val result = MarketDataSyncCoordinator(source, store, checkpoints, { 1234L }, 2)
            .synchronize(symbol, interval, 0L, 4 * interval.durationMillis)
        assertEquals(4, result.candlesPersisted)
        assertEquals(2, result.pagesPersisted)
        assertEquals(3 * interval.durationMillis, checkpoints.value?.lastClosedOpenTime)
        assertEquals(4, store.candles.size)
    }

    @Test fun doesNotAdvanceCheckpointWhenPageContainsGap() = runSuspend {
        val store = MemoryStore()
        val checkpoints = MemoryCheckpoints()
        val source = ClosedCandlePageSource { _, _, start, _, _ -> listOf(candle(start), candle(start + 2 * interval.durationMillis)) }
        val coordinator = MarketDataSyncCoordinator(source, store, checkpoints, { 1234L }, 3)
        assertFailsWith<IllegalArgumentException> { coordinator.synchronize(symbol, interval, 0L, 3 * interval.durationMillis) }
        assertNull(checkpoints.value)
        assertEquals(0, store.candles.size)
    }

    @Test fun resumesFromLastPersistedCandleInsteadOfRepeatingCheckpointedWindow() = runSuspend {
        val store = MemoryStore()
        val checkpoints = MemoryCheckpoints()
        checkpoints.value = MarketDataCheckpoint(symbol, interval, interval.durationMillis, 10L)
        val requestedStarts = mutableListOf<Long>()
        val source = ClosedCandlePageSource { _, i, start, end, limit ->
            requestedStarts += start
            generateSequence(start) { it + i.durationMillis }.takeWhile { it <= end }.take(limit).map(::candle).toList()
        }
        val result = MarketDataSyncCoordinator(source, store, checkpoints, { 2000L }, 2)
            .synchronize(symbol, interval, 0L, 4 * interval.durationMillis)
        assertEquals(listOf(2 * interval.durationMillis), requestedStarts)
        assertEquals(2, result.candlesPersisted)
        assertEquals(3 * interval.durationMillis, checkpoints.value?.lastClosedOpenTime)
    }
}
