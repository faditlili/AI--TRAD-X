package com.aitradx.trading

import java.math.BigDecimal
import java.math.RoundingMode

/** Shared conversion boundary for legacy Double APIs. Never use BigDecimal(Double). */
object DecimalAccounting {
    fun fromDouble(value: Double, field: String): BigDecimal {
        require(value.isFinite()) { "$field must be finite" }
        return BigDecimal.valueOf(value)
    }

    fun toFiniteDouble(value: BigDecimal, field: String): Double =
        value.toDouble().also { require(it.isFinite()) { "$field exceeds supported Double projection" } }

    fun dividePercent(numerator: BigDecimal, denominator: BigDecimal): BigDecimal {
        require(denominator > BigDecimal.ZERO) { "denominator must be positive" }
        return numerator.multiply(BigDecimal("100"))
            .divide(denominator, 34, RoundingMode.HALF_EVEN)
    }

    fun quantityDown(value: BigDecimal, scale: Int): BigDecimal {
        require(scale in 0..18)
        return value.setScale(scale, RoundingMode.DOWN)
    }
}

data class ExactPosition(
    val id: String,
    val symbol: String,
    val side: PositionSide,
    val quantity: BigDecimal,
    val entryPrice: BigDecimal,
    val openedAt: Long
) {
    init {
        require(id.isNotBlank() && symbol.isNotBlank())
        require(quantity > BigDecimal.ZERO && entryPrice > BigDecimal.ZERO && openedAt >= 0)
    }
}

data class ExactPaperOrder(
    val id: String,
    val symbol: String,
    val side: OrderSide,
    val quantity: BigDecimal,
    val limitPrice: BigDecimal?,
    val createdAt: Long
) {
    init {
        require(id.isNotBlank() && symbol.isNotBlank())
        require(quantity > BigDecimal.ZERO)
        require(limitPrice == null || limitPrice > BigDecimal.ZERO)
        require(createdAt >= 0)
    }
}

data class ExactPaperFill(
    val orderId: String,
    val quantity: BigDecimal,
    val price: BigDecimal,
    val notional: BigDecimal,
    val fee: BigDecimal,
    val filledAt: Long
)

class ExactPaperExecution(private val feeRate: BigDecimal) {
    init { require(feeRate >= BigDecimal.ZERO && feeRate < BigDecimal.ONE) }

    fun fill(order: ExactPaperOrder, marketPrice: BigDecimal, now: Long): ExactPaperFill? {
        require(marketPrice > BigDecimal.ZERO)
        require(now >= order.createdAt)
        val limit = order.limitPrice
        val executionPrice = when {
            limit == null -> marketPrice
            order.side == OrderSide.BUY && marketPrice <= limit -> marketPrice
            order.side == OrderSide.SELL && marketPrice >= limit -> marketPrice
            else -> return null
        }
        val notional = order.quantity.multiply(executionPrice)
        val fee = notional.multiply(feeRate)
        return ExactPaperFill(order.id, order.quantity, executionPrice, notional, fee, now)
    }
}
