package com.aitradx.app.data.local

import androidx.room3.withWriteTransaction
import com.aitradx.market.Candle
import com.aitradx.market.CandleSeriesValidator
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketDataCheckpoint
import com.aitradx.market.MarketDataSyncPersistence
import com.aitradx.market.MarketSymbol

/** Commits each candle page and its checkpoint in the same Room write transaction. */
class RoomMarketDataSyncPersistence(
    private val database: AiTradXDatabase
) : MarketDataSyncPersistence {
    private val dao get() = database.marketDao()

    override suspend fun loadCheckpoint(
        symbol: MarketSymbol,
        interval: CandleInterval
    ): MarketDataCheckpoint? {
        val row = dao.checkpoint(symbol.value, interval.wireValue) ?: return null
        return MarketDataCheckpoint(symbol, interval, row.lastClosedOpenTime, row.updatedAt)
    }

    override suspend fun commitPage(
        candles: List<Candle>,
        checkpoint: MarketDataCheckpoint
    ) {
        require(candles.isNotEmpty()) { "cannot commit an empty candle page" }
        val validationError = CandleSeriesValidator.validateClosedSeries(candles)
        require(validationError == null) { "candle page rejected: $validationError" }
        require(candles.all {
            it.symbol == checkpoint.symbol.value && it.interval == checkpoint.interval.wireValue
        }) { "candle page and checkpoint identify different market series" }
        require(candles.last().openTime == checkpoint.lastClosedOpenTime) {
            "checkpoint must identify the final candle in the committed page"
        }

        database.withWriteTransaction {
            val existing = dao.checkpoint(checkpoint.symbol.value, checkpoint.interval.wireValue)
            require(existing == null || checkpoint.lastClosedOpenTime >= existing.lastClosedOpenTime) {
                "checkpoint regression rejected"
            }
            dao.upsertCandles(candles.map { candle ->
                CandleEntity(
                    candle.symbol, candle.interval, candle.openTime, candle.closeTime,
                    candle.open, candle.high, candle.low, candle.close, candle.volume,
                    candle.isClosed, candle.source, System.currentTimeMillis(),
                    candle.openDecimal, candle.highDecimal, candle.lowDecimal,
                    candle.closeDecimal, candle.volumeDecimal
                )
            })
            dao.saveCheckpoint(
                MarketCheckpointEntity(
                    checkpoint.symbol.value, checkpoint.interval.wireValue,
                    checkpoint.lastClosedOpenTime, checkpoint.updatedAt
                )
            )
        }
    }
}
