package com.aitradx.trading

import java.math.BigDecimal

data class AccountBalance(
    val currency: String,
    val available: Double,
    val locked: Double,
    val updatedAt: Long
) {
    init {
        require(currency.isNotBlank() && available.isFinite() && locked.isFinite())
        require(available >= 0 && locked >= 0 && updatedAt >= 0)
    }

    val totalExact: BigDecimal
        get() = BigDecimal.valueOf(available).add(BigDecimal.valueOf(locked))

    /** Compatibility projection; use totalExact for ledger/accounting comparisons. */
    val total: Double get() = totalExact.toDouble()
}
