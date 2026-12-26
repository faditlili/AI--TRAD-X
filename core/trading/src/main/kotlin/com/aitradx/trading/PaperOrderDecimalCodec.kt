package com.aitradx.trading

import java.math.BigDecimal

/**
 * Canonical decimal text for durable paper-order amounts.
 * New persisted values must not round-trip through SQLite REAL columns.
 */
object PaperOrderDecimalCodec {
    fun encode(value: Double): String {
        require(value.isFinite() && value > 0.0) { "amount must be finite and positive" }
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    fun encodeNullable(value: Double?): String? = value?.let(::encode)
}
