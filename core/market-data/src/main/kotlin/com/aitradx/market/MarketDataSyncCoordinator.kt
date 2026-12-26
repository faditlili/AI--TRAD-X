package com.aitradx.market

/**
 * Fetches closed candles in bounded REST windows and advances the durable
 * checkpoint only after the corresponding batch has been accepted by storage.
 * The caller supplies an exchange-time-aligned exclusive upper bound.
 * Storage must make appendValidated idempotent so a crash before checkpoint
 * save can safely replay the last page.
 */
fun interface ClosedCandlePageSource {
    fun fetch(symbol: MarketSymbol, interval: CandleInterval, startTimeInclusive: Long, endTimeInclusive: Long, limit: Int): List<Candle>
}

data class MarketSyncResult(
    val symbol: MarketSymbol,
    val interval: CandleInterval,
    val firstOpenTime: Long?,
    val lastOpenTime: Long?,
    val candlesPersisted: Int,
    val pagesPersisted: Int,
    val checkpointAdvanced: Boolean
)

class MarketDataSyncCoordinator(
    private val source: ClosedCandlePageSource,
    private val candleStore: HistoricalCandleStore,
    private val checkpointStore: MarketDataCheckpointStore,
    private val nowMillis: () -> Long,
    private val pageLimit: Int = 500
) {
    init { require(pageLimit in 1..1000) }

    suspend fun synchronize(
        symbol: MarketSymbol,
        interval: CandleInterval,
        bootstrapFromOpenTime: Long,
        toExclusive: Long
    ): MarketSyncResult {
        require(bootstrapFromOpenTime >= 0)
        require(toExclusive > bootstrapFromOpenTime)
        val checkpoint = checkpointStore.load(symbol, interval)
        require(checkpoint == null || (checkpoint.symbol == symbol && checkpoint.interval == interval)) {
            "checkpoint identity does not match requested market series"
        }
        val duration = interval.durationMillis
        val from = checkpoint?.let {
            require(it.lastClosedOpenTime <= Long.MAX_VALUE - duration) { "checkpoint timestamp overflow" }
            it.lastClosedOpenTime + duration
        } ?: bootstrapFromOpenTime
        if (from >= toExclusive) return MarketSyncResult(symbol, interval, null, null, 0, 0, false)

        val maxPageSpan = Math.multiplyExact(duration, pageLimit.toLong())
        var cursor = from
        var persisted = 0
        var pages = 0
        var firstOpen: Long? = null
        var lastOpen: Long? = null

        while (cursor < toExclusive) {
            val pageEndExclusive = minOf(toExclusive,
                if (cursor > Long.MAX_VALUE - maxPageSpan) Long.MAX_VALUE else cursor + maxPageSpan)
            val page = source.fetch(symbol, interval, cursor, pageEndExclusive - 1L, pageLimit)
            require(page.isNotEmpty()) { "backfill returned no candles for [$cursor, $pageEndExclusive)" }
            require(page.size <= pageLimit) { "backfill page exceeded requested limit" }
            val validationError = CandleSeriesValidator.validateClosedSeries(page)
            require(validationError == null) { "backfill page rejected: $validationError" }

            var expectedOpen = cursor
            for (candle in page) {
                require(candle.symbol == symbol.value && candle.interval == interval.wireValue) {
                    "backfill page contains a different market series"
                }
                require(candle.openTime == expectedOpen) {
                    "backfill gap or misaligned candle: expected $expectedOpen, got ${candle.openTime}"
                }
                require(candle.openTime < pageEndExclusive) { "backfill returned a candle outside requested window" }
                require(candle.openTime <= Long.MAX_VALUE - duration) { "candle timestamp overflow" }
                expectedOpen = candle.openTime + duration
            }

            // Persist first and checkpoint second: crash recovery replays safely
            // because candle identity is (symbol, interval, openTime).
            candleStore.appendValidated(page)
            val last = page.last().openTime
            val timestamp = nowMillis()
            require(timestamp >= 0) { "clock returned a negative timestamp" }
            checkpointStore.save(MarketDataCheckpoint(symbol, interval, last, timestamp))

            if (firstOpen == null) firstOpen = page.first().openTime
            lastOpen = last
            persisted += page.size
            pages++
            cursor = expectedOpen
        }

        return MarketSyncResult(symbol, interval, firstOpen, lastOpen, persisted, pages, lastOpen != null)
    }
}
