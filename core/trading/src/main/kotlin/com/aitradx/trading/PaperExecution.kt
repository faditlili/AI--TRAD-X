package com.aitradx.trading

import java.math.BigDecimal

data class PaperFill(
    val orderId: String,
    val quantity: Double,
    val price: Double,
    val fee: Double,
    val filledAt: Long
)

class PaperExecution(private val feeRate: Double) {
    init { require(feeRate.isFinite() && feeRate >= 0.0 && feeRate < 1.0) }

    fun fillExact(order: ExactPaperOrder, marketPrice: BigDecimal, now: Long): ExactPaperFill? =
        ExactPaperExecution(BigDecimal.valueOf(feeRate)).fill(order, marketPrice, now)

    /** Compatibility boundary: calculation is decimal; output remains Double for existing callers. */
    fun fill(order: PaperOrder, marketPrice: Double, now: Long): PaperFill? {
        require(marketPrice.isFinite() && marketPrice > 0.0)
        val exactOrder = ExactPaperOrder(
            order.id, order.symbol, order.side,
            BigDecimal.valueOf(order.quantity),
            order.limitPrice?.let(BigDecimal::valueOf),
            order.createdAt
        )
        val exactFill = fillExact(exactOrder, BigDecimal.valueOf(marketPrice), now) ?: return null
        return PaperFill(
            orderId = exactFill.orderId,
            quantity = DecimalAccounting.toFiniteDouble(exactFill.quantity, "fill quantity"),
            price = DecimalAccounting.toFiniteDouble(exactFill.price, "fill price"),
            fee = DecimalAccounting.toFiniteDouble(exactFill.fee, "fill fee"),
            filledAt = exactFill.filledAt
        )
    }
}
