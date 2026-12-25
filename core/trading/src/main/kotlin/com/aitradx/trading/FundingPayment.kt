package com.aitradx.trading

import java.math.BigDecimal

data class FundingPayment(
    val symbol: String,
    val positionSide: PositionSide,
    val notional: Double,
    val fundingRate: Double,
    val settledAt: Long
) {
    init {
        require(symbol.isNotBlank() && notional.isFinite() && notional >= 0)
        require(fundingRate.isFinite() && settledAt >= 0)
    }

    val amountExact: BigDecimal
        get() {
            val sign = if (positionSide == PositionSide.LONG) BigDecimal("-1") else BigDecimal.ONE
            return BigDecimal.valueOf(notional).multiply(BigDecimal.valueOf(fundingRate)).multiply(sign)
        }

    val amount: Double get() = amountExact.toDouble()
}
