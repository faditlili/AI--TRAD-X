package com.aitradx.market

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ClosedCandleStreamIngestorTest {
    private val symbol = MarketSymbol("BTCUSDT")
    private val interval = CandleInterval.M1

    private class MemoryPersistence(
        var checkpoint: MarketDataCheckpoint? = null
    ) : MarketDataSyncPersistence {
        val candles = mutableListOf<Candle>()
        override suspend fun loadCheckpoint(symbol: MarketSymbol, interval: CandleInterval) =
            checkpoint?.takeIf { it.symbol == symbol && it.interval == interval }

        override suspend fun commitPage(candles: List<Candle>, checkpoint: MarketDataCheckpoint) {
            require(CandleSeriesValidator.validateClosedSeries(candles) == null)
            require(candles.last().openTime == checkpoint.lastClosedOpenTime)
            require(this.checkpoint == null ||
                checkpoint.lastClosedOpenTime >= this.checkpoint!!.lastClosedOpenTime)
            this.candles += candles
            this.checkpoint = checkpoint
        }
    }

    private fun candle(open: Long, closed: Boolean = true) = Candle(
        symbol.value, interval.wireValue, open, open + interval.durationMillis - 1L,
        10.0, 11.0, 9.0, 10.0, 1.0, closed, "binance"
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { outcome = result }
        })
        return checkNotNull(outcome) { "test coroutine unexpectedly suspended" }.getOrThrow()
    }

    @Test fun persistsOnlyTheNextContiguousClosedCandle() = runSuspend {
        val persistence = MemoryPersistence(
            MarketDataCheckpoint(symbol, interval, 2L * interval.durationMillis, 100L)
        )
        val ingestor = ClosedCandleStreamIngestor(persistence, symbol, interval) { 200L }
        val result = ingestor.accept(candle(3L * interval.durationMillis))
        assertEquals(
            StreamCandleIngestionResult.Persisted(3L * interval.durationMillis),
            result
        )
        assertEquals(3L * interval.durationMillis, persistence.checkpoint?.lastClosedOpenTime)
        assertEquals(1, persistence.candles.size)
    }

    @Test fun duplicateOrOlderStreamEventsNeverRewriteCheckpoint() = runSuspend {
        val persistedAt = 100L
        val checkpointTime = 2L * interval.durationMillis
        val persistence = MemoryPersistence(MarketDataCheckpoint(symbol, interval, checkpointTime, persistedAt))
        val result = ClosedCandleStreamIngestor(persistence, symbol, interval)
            .accept(candle(checkpointTime))
        assertEquals(StreamCandleIngestionResult.Duplicate, result)
        assertEquals(persistedAt, persistence.checkpoint?.updatedAt)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun gapRequestsRestBackfillWithoutPersistingLaterCandle() = runSuspend {
        val checkpointTime = 2L * interval.durationMillis
        val persistence = MemoryPersistence(MarketDataCheckpoint(symbol, interval, checkpointTime, 100L))
        val result = ClosedCandleStreamIngestor(persistence, symbol, interval)
            .accept(candle(4L * interval.durationMillis))
        assertEquals(
            StreamCandleIngestionResult.BackfillRequired(
                3L * interval.durationMillis,
                4L * interval.durationMillis
            ),
            result
        )
        assertEquals(checkpointTime, persistence.checkpoint?.lastClosedOpenTime)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun missingCheckpointRequiresBootstrapBackfill() = runSuspend {
        val persistence = MemoryPersistence()
        val result = ClosedCandleStreamIngestor(persistence, symbol, interval)
            .accept(candle(0L))
        assertEquals(StreamCandleIngestionResult.BackfillRequired(null, 0L), result)
        assertNull(persistence.checkpoint)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun openCandlesAreRejectedAndNeverAdvanceCheckpoint() = runSuspend {
        val persistence = MemoryPersistence(
            MarketDataCheckpoint(symbol, interval, 0L, 100L)
        )
        val result = ClosedCandleStreamIngestor(persistence, symbol, interval)
            .accept(candle(interval.durationMillis, closed = false))
        assertIs<StreamCandleIngestionResult.Rejected>(result)
        assertEquals(0L, persistence.checkpoint?.lastClosedOpenTime)
        assertEquals(0, persistence.candles.size)
    }

    @Test fun mismatchedSeriesAndUnalignedTimestampsAreRejected() = runSuspend {
        val persistence = MemoryPersistence(
            MarketDataCheckpoint(symbol, interval, 0L, 100L)
        )
        val ingestor = ClosedCandleStreamIngestor(persistence, symbol, interval)
        val wrongSymbol = ingestor.accept(candle(interval.durationMillis).copy(symbol = "ETHUSDT"))
        val unaligned = ingestor.accept(candle(interval.durationMillis + 1L))
        assertIs<StreamCandleIngestionResult.Rejected>(wrongSymbol)
        assertIs<StreamCandleIngestionResult.Rejected>(unaligned)
        assertEquals(0L, persistence.checkpoint?.lastClosedOpenTime)
        assertEquals(0, persistence.candles.size)
    }
}
