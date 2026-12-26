package com.aitradx.trading

import java.math.BigDecimal

data class FeeSchedule(val makerRate: Double, val takerRate: Double) {
    init {
        require(makerRate.isFinite() && takerRate.isFinite() && makerRate >= 0.0 && takerRate >= 0.0)
    }

    fun feeExact(notional: BigDecimal, isMaker: Boolean): BigDecimal {
        require(notional >= BigDecimal.ZERO)
        val rate = BigDecimal.valueOf(if (isMaker) makerRate else takerRate)
        return notional.multiply(rate)
    }

    fun fee(notional: Double, isMaker: Boolean): Double {
        val result = feeExact(DecimalAccounting.fromDouble(notional, "notional"), isMaker)
        return DecimalAccounting.toFiniteDouble(result, "fee")
    }
}
