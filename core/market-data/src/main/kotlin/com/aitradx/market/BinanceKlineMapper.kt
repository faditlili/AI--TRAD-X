package com.aitradx.market

import java.math.BigDecimal

object BinanceKlineMapper {
    fun map(event: BinanceKlineEvent): CandleMappingResult {
        if (runCatching { MarketSymbol(event.symbol) }.isFailure) {
            return CandleMappingResult.Rejected(listOf("invalid market symbol"))
        }
        if (CandleInterval.fromWire(event.interval) == null) {
            return CandleMappingResult.Rejected(listOf("unsupported interval"))
        }
        val raw = listOf(event.open, event.high, event.low, event.close, event.volume)
        val decimals = raw.map { runCatching { BigDecimal(it) }.getOrNull() }
        if (decimals.any { it == null }) {
            return CandleMappingResult.Rejected(listOf("non-numeric decimal kline field"))
        }
        val values = decimals.filterNotNull()
        if (values.any { it.precision() > 1000 || it.scale() > 1000 }) {
            return CandleMappingResult.Rejected(listOf("decimal precision exceeds safety limit"))
        }
        val projections = values.map { it.toDouble() }
        if (projections.any { !it.isFinite() }) {
            return CandleMappingResult.Rejected(listOf("kline value exceeds supported numeric projection"))
        }
        val candle = Candle(
            symbol = event.symbol,
            interval = event.interval,
            openTime = event.openTime,
            closeTime = event.closeTime,
            open = projections[0],
            high = projections[1],
            low = projections[2],
            close = projections[3],
            volume = projections[4],
            isClosed = event.closed,
            source = "binance",
            openDecimal = values[0].toPlainString(),
            highDecimal = values[1].toPlainString(),
            lowDecimal = values[2].toPlainString(),
            closeDecimal = values[3].toPlainString(),
            volumeDecimal = values[4].toPlainString()
        )
        val errors = CandleValidator.validate(candle).map { "${it.field}: ${it.reason}" }
        return if (errors.isEmpty()) CandleMappingResult.Accepted(candle)
        else CandleMappingResult.Rejected(errors)
    }
}
