package com.aitradx.app.data.local

import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleSeriesValidator
import com.aitradx.market.HistoricalCandleStore
import com.aitradx.market.MarketSymbol

/**
 * Historical storage accepts only one ordered, closed, non-overlapping series.
 * Partial WebSocket klines must never overwrite the historical source of truth.
 */
class RoomCandleStore(private val dao: MarketDao) : HistoricalCandleStore {
    override suspend fun read(
        symbol: MarketSymbol,
        interval: CandleInterval,
        fromInclusive: Long,
        toExclusive: Long
    ): List<Candle> {
        require(fromInclusive >= 0 && toExclusive > fromInclusive)
        return dao.candlesRange(symbol.value, interval.wireValue, fromInclusive, toExclusive)
            .map { it.toDomain() }
    }

    override suspend fun appendValidated(candles: List<Candle>) {
        val validationError = CandleSeriesValidator.validateClosedSeries(candles)
        require(validationError == null) {
            "historical candle batch rejected: ${validationError ?: "unknown validation error"}"
        }
        dao.upsertCandles(candles.map { it.toEntity() })
    }

    private fun Candle.toEntity() = CandleEntity(
        symbol, interval, openTime, closeTime, open, high, low, close, volume, isClosed,
        source, System.currentTimeMillis(), openDecimal, highDecimal, lowDecimal, closeDecimal, volumeDecimal
    )

    private fun CandleEntity.toDomain() = Candle(
        symbol, interval, openTime, closeTime, open, high, low, close, volume, isClosed, source,
        openDecimal, highDecimal, lowDecimal, closeDecimal, volumeDecimal
    )
}
