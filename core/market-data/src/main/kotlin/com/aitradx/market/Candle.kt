package com.aitradx.market

/**
 * Candle keeps Double projections for existing UI/indicator APIs and optional
 * original decimal strings for exact financial calculations. Exchange adapters
 * should populate the decimal fields directly from wire-format strings.
 */
data class Candle(
    val symbol: String,
    val interval: String,
    val openTime: Long,
    val closeTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean,
    val source: String,
    val openDecimal: String? = null,
    val highDecimal: String? = null,
    val lowDecimal: String? = null,
    val closeDecimal: String? = null,
    val volumeDecimal: String? = null
)
