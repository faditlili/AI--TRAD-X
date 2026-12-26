package com.aitradx.market

/**
 * Validates chart input as one chronological series. Gaps are permitted so the
 * renderer can preserve elapsed time; overlaps, mixed instruments and open
 * candles are rejected rather than silently normalized.
 */
object CandleSeriesValidator {
    fun validateClosedSeries(candles: List<Candle>): String? {
        if (candles.isEmpty()) return "empty candle series"
        val first = candles.first()
        val interval = CandleInterval.fromWire(first.interval)
            ?: return "unsupported candle timeframe"

        for ((index, candle) in candles.withIndex()) {
            if (CandleValidator.validate(candle).isNotEmpty()) {
                return "invalid candle at index $index"
            }
            if (!candle.isClosed) return "unclosed candle at index $index"
            if (candle.symbol != first.symbol || candle.interval != first.interval) {
                return "mixed symbols or timeframes"
            }
            if (candle.closeTime - candle.openTime + 1L != interval.durationMillis) {
                return "candle duration does not match timeframe"
            }
            if (index > 0) {
                val previous = candles[index - 1]
                if (candle.openTime <= previous.openTime) {
                    return "duplicate or non-chronological candle timestamps"
                }
                if (candle.openTime <= previous.closeTime) {
                    return "overlapping candle time ranges"
                }
            }
        }
        return null
    }
}
