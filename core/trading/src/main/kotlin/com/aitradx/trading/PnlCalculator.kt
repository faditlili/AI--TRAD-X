package com.aitradx.trading

import java.math.BigDecimal

object PnlCalculator {
    fun grossExact(position: ExactPosition, exitPrice: BigDecimal): BigDecimal {
        require(exitPrice > BigDecimal.ZERO)
        val delta = if (position.side == PositionSide.LONG) {
            exitPrice.subtract(position.entryPrice)
        } else {
            position.entryPrice.subtract(exitPrice)
        }
        return delta.multiply(position.quantity)
    }

    fun netExact(
        position: ExactPosition,
        exitPrice: BigDecimal,
        entryFee: BigDecimal,
        exitFee: BigDecimal
    ): BigDecimal {
        require(entryFee >= BigDecimal.ZERO && exitFee >= BigDecimal.ZERO)
        return grossExact(position, exitPrice).subtract(entryFee).subtract(exitFee)
    }

    fun gross(position: Position, exitPrice: Double): Double {
        val exact = ExactPosition(
            position.id, position.symbol, position.side,
            DecimalAccounting.fromDouble(position.quantity, "quantity"),
            DecimalAccounting.fromDouble(position.entryPrice, "entryPrice"),
            position.openedAt
        )
        return DecimalAccounting.toFiniteDouble(
            grossExact(exact, DecimalAccounting.fromDouble(exitPrice, "exitPrice")), "gross PnL"
        )
    }

    fun net(position: Position, exitPrice: Double, entryFee: Double, exitFee: Double): Double {
        val exact = ExactPosition(
            position.id, position.symbol, position.side,
            DecimalAccounting.fromDouble(position.quantity, "quantity"),
            DecimalAccounting.fromDouble(position.entryPrice, "entryPrice"),
            position.openedAt
        )
        val result = netExact(
            exact,
            DecimalAccounting.fromDouble(exitPrice, "exitPrice"),
            DecimalAccounting.fromDouble(entryFee, "entryFee"),
            DecimalAccounting.fromDouble(exitFee, "exitFee")
        )
        return DecimalAccounting.toFiniteDouble(result, "net PnL")
    }
}
