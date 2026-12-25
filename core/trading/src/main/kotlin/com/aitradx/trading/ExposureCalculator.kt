package com.aitradx.trading

import java.math.BigDecimal

object ExposureCalculator {
    fun notionalExact(positions: List<ExactPosition>, markPrices: Map<String, BigDecimal>): BigDecimal =
        positions.fold(BigDecimal.ZERO) { total, position ->
            val price = markPrices[position.symbol] ?: error("missing mark price for ${position.symbol}")
            require(price > BigDecimal.ZERO)
            total.add(position.quantity.multiply(price))
        }

    fun notional(positions: List<Position>, markPrices: Map<String, Double>): Double {
        val exactPositions = positions.map {
            ExactPosition(
                it.id, it.symbol, it.side,
                DecimalAccounting.fromDouble(it.quantity, "quantity"),
                DecimalAccounting.fromDouble(it.entryPrice, "entryPrice"),
                it.openedAt
            )
        }
        val exactPrices = markPrices.mapValues { DecimalAccounting.fromDouble(it.value, "markPrice") }
        return DecimalAccounting.toFiniteDouble(notionalExact(exactPositions, exactPrices), "exposure")
    }
}
