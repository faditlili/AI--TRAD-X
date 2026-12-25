package com.aitradx.trading

import java.math.BigDecimal
import java.math.RoundingMode

object PositionSizer {
    fun quantityExact(
        equity: BigDecimal,
        riskPct: BigDecimal,
        entryPrice: BigDecimal,
        stopPrice: BigDecimal,
        quantityScale: Int
    ): BigDecimal? {
        if (equity <= BigDecimal.ZERO || riskPct <= BigDecimal.ZERO ||
            riskPct > BigDecimal("100") || entryPrice <= BigDecimal.ZERO ||
            stopPrice <= BigDecimal.ZERO || entryPrice.compareTo(stopPrice) == 0 ||
            quantityScale !in 0..18
        ) return null
        val riskCash = equity.multiply(riskPct).divide(BigDecimal("100"))
        val distance = entryPrice.subtract(stopPrice).abs()
        return riskCash.divide(distance, quantityScale, RoundingMode.DOWN)
            .takeIf { it > BigDecimal.ZERO }
    }

    fun quantity(equity: Double, riskPct: Double, entryPrice: Double, stopPrice: Double): Double? {
        if (!equity.isFinite() || !riskPct.isFinite() || !entryPrice.isFinite() || !stopPrice.isFinite()) return null
        val exact = quantityExact(
            BigDecimal.valueOf(equity), BigDecimal.valueOf(riskPct),
            BigDecimal.valueOf(entryPrice), BigDecimal.valueOf(stopPrice), 18
        ) ?: return null
        return exact.toDouble().takeIf { it.isFinite() && it > 0.0 }
    }
}
