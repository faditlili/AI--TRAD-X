package com.aitradx.market

/**
 * Accepts only the next contiguous, exchange-closed candle from a live stream.
 *
 * REST remains the recovery authority: an absent checkpoint or any gap asks the
 * owner to backfill before more stream candles can be committed. Open klines are
 * deliberately display-only and never advance durable analysis state.
 */
sealed interface StreamCandleIngestionResult {
    data class Persisted(val openTime: Long) : StreamCandleIngestionResult
    data object Duplicate : StreamCandleIngestionResult
    data class BackfillRequired(
        val expectedOpenTime: Long?,
        val receivedOpenTime: Long
    ) : StreamCandleIngestionResult
    data class Rejected(val reason: String) : StreamCandleIngestionResult
}

class ClosedCandleStreamIngestor(
    private val persistence: MarketDataSyncPersistence,
    private val symbol: MarketSymbol,
    private val interval: CandleInterval,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun accept(candle: Candle): StreamCandleIngestionResult {
        if (candle.symbol != symbol.value || candle.interval != interval.wireValue) {
            return StreamCandleIngestionResult.Rejected("stream candle identity mismatch")
        }
        if (!candle.isClosed) {
            return StreamCandleIngestionResult.Rejected("open candle cannot be persisted")
        }
        val validation = CandleSeriesValidator.validateClosedSeries(listOf(candle))
        if (validation != null) return StreamCandleIngestionResult.Rejected(validation)
        if (!interval.isAlignedOpenTime(candle.openTime)) {
            return StreamCandleIngestionResult.Rejected("stream candle timestamp is not interval-aligned")
        }

        val checkpoint = persistence.loadCheckpoint(symbol, interval)
            ?: return StreamCandleIngestionResult.BackfillRequired(null, candle.openTime)
        val duration = interval.durationMillis
        if (checkpoint.lastClosedOpenTime > Long.MAX_VALUE - duration) {
            return StreamCandleIngestionResult.Rejected("market checkpoint timestamp overflow")
        }
        val expected = checkpoint.lastClosedOpenTime + duration
        if (candle.openTime <= checkpoint.lastClosedOpenTime) {
            return StreamCandleIngestionResult.Duplicate
        }
        if (candle.openTime != expected) {
            return StreamCandleIngestionResult.BackfillRequired(expected, candle.openTime)
        }

        val committedAt = nowMillis()
        require(committedAt >= 0L) { "clock returned a negative timestamp" }
        persistence.commitPage(
            listOf(candle),
            MarketDataCheckpoint(symbol, interval, candle.openTime, committedAt)
        )
        return StreamCandleIngestionResult.Persisted(candle.openTime)
    }
}
