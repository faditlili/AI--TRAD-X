package com.aitradx.trading

import java.math.BigDecimal

data class ClosedPosition(
    val position: Position,
    val exitPrice: Double,
    val closedAt: Long,
    val grossPnl: Double,
    val fees: Double,
    val netPnl: Double
) {
    init {
        require(exitPrice.isFinite() && exitPrice > 0 && closedAt >= position.openedAt)
        require(grossPnl.isFinite() && fees.isFinite() && fees >= 0 && netPnl.isFinite())
    }

    val grossPnlExact: BigDecimal get() = BigDecimal.valueOf(grossPnl)
    val feesExact: BigDecimal get() = BigDecimal.valueOf(fees)
    val netPnlExact: BigDecimal get() = BigDecimal.valueOf(netPnl)
}
