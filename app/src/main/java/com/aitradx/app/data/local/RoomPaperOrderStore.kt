package com.aitradx.app.data.local

import com.aitradx.trading.OrderState
import com.aitradx.trading.PaperOrder
import com.aitradx.trading.PaperOrderDecimalCodec

class RoomPaperOrderStore(private val dao: PaperTradingDao) {
    suspend fun save(order: PaperOrder, state: OrderState, updatedAt: Long) {
        require(updatedAt >= order.createdAt)
        dao.upsert(
            PaperOrderEntity(
                id = order.id,
                symbol = order.symbol,
                side = order.side.name,
                quantity = order.quantity,
                limitPrice = order.limitPrice,
                state = state.name,
                createdAt = order.createdAt,
                updatedAt = updatedAt,
                quantityDecimal = PaperOrderDecimalCodec.encode(order.quantity),
                limitPriceDecimal = PaperOrderDecimalCodec.encodeNullable(order.limitPrice)
            )
        )
    }

    suspend fun openOrders(): List<PaperOrderEntity> = dao.openOrders()
}
