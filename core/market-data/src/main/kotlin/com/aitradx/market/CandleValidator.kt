package com.aitradx.market

import java.math.BigDecimal

data class DataViolation(val field: String, val reason: String)

object CandleValidator {
    fun validate(c: Candle): List<DataViolation> = buildList {
        if (c.symbol.isBlank()) add(DataViolation("symbol", "blank"))
        if (CandleInterval.fromWire(c.interval) == null) add(DataViolation("interval", "unsupported interval"))
        if (c.openTime < 0 || c.closeTime < c.openTime) add(DataViolation("time", "invalid range"))
        if (listOf(c.open, c.high, c.low, c.close).any { !it.isFinite() || it <= 0.0 }) {
            add(DataViolation("ohlc", "prices must be finite and positive"))
        }
        if (!c.volume.isFinite() || c.volume < 0.0) add(DataViolation("volume", "invalid volume"))

        fun exact(field: String, raw: String?): BigDecimal? {
            if (raw == null) return null
            return try {
                BigDecimal(raw).also {
                    if (it.precision() > 1000 || it.scale() > 1000) {
                        add(DataViolation(field, "decimal precision exceeds safety limit"))
                        return null
                    }
                }
            } catch (_: NumberFormatException) {
                add(DataViolation(field, "invalid decimal string"))
                null
            }
        }

        val rawDecimals = listOf(c.openDecimal, c.highDecimal, c.lowDecimal, c.closeDecimal, c.volumeDecimal)
        if (rawDecimals.any { it != null } && rawDecimals.any { it == null }) {
            add(DataViolation("decimalFields", "original decimal fields must be supplied together"))
        }
        val o = exact("openDecimal", c.openDecimal)
        val h = exact("highDecimal", c.highDecimal)
        val l = exact("lowDecimal", c.lowDecimal)
        val close = exact("closeDecimal", c.closeDecimal)
        val volume = exact("volumeDecimal", c.volumeDecimal)
        val decimalProjectionPairs = listOf(
            "openDecimal" to (o to c.open),
            "highDecimal" to (h to c.high),
            "lowDecimal" to (l to c.low),
            "closeDecimal" to (close to c.close),
            "volumeDecimal" to (volume to c.volume)
        )
        decimalProjectionPairs.forEach { (field, pair) ->
            val (decimal, projection) = pair
            if (decimal != null && decimal.toDouble() != projection) {
                add(DataViolation(field, "decimal source and compatibility projection disagree"))
            }
        }
        if (listOf(o, h, l, close).any { it != null && it <= BigDecimal.ZERO }) {
            add(DataViolation("ohlcDecimal", "prices must be positive"))
        }
        if (volume != null && volume < BigDecimal.ZERO) {
            add(DataViolation("volumeDecimal", "volume cannot be negative"))
        }
        if (o != null && h != null && l != null && close != null) {
            if (h < listOf(o, close, l).maxOrNull()!!) add(DataViolation("highDecimal", "inconsistent OHLC"))
            if (l > listOf(o, close, h).minOrNull()!!) add(DataViolation("lowDecimal", "inconsistent OHLC"))
        } else {
            if (c.high < maxOf(c.open, c.close, c.low)) add(DataViolation("high", "inconsistent OHLC"))
            if (c.low > minOf(c.open, c.close, c.high)) add(DataViolation("low", "inconsistent OHLC"))
        }
        if (c.source.isBlank()) add(DataViolation("source", "provenance required"))
    }
}
