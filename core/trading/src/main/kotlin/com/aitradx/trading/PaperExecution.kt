package com.aitradx.trading

data class PaperFill(
    val orderId: String,
    val quantity: Double,
    val price: Double,
    val fee: Double,
    val filledAt: Long
)

class PaperExecution(private val feeRate: Double) {
    init { require(feeRate.isFinite() && feeRate >= 0.0) }

    /** Returns null when a limit order has not reached its limit price. */
    fun fill(order: PaperOrder, marketPrice: Double, now: Long): PaperFill? {
        require(marketPrice.isFinite() && marketPrice > 0.0)
        val executionPrice = when {
            order.limitPrice == null -> marketPrice
            order.side == OrderSide.BUY && marketPrice <= order.limitPrice -> marketPrice
            order.side == OrderSide.SELL && marketPrice >= order.limitPrice -> marketPrice
            else -> return null
        }
        return PaperFill(
            orderId = order.id,
            quantity = order.quantity,
            price = executionPrice,
            fee = order.quantity * executionPrice * feeRate,
            filledAt = now
        )
    }
}
