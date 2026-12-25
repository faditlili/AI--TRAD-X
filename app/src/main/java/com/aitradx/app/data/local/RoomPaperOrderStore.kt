package com.aitradx.app.data.local
import com.aitradx.trading.OrderSide
import com.aitradx.trading.OrderState
import com.aitradx.trading.PaperOrder
class RoomPaperOrderStore(private val dao:PaperTradingDao) {
 suspend fun save(order:PaperOrder,state:OrderState,updatedAt:Long) {
  require(updatedAt>=order.createdAt)
  dao.upsert(PaperOrderEntity(order.id,order.symbol,order.side.name,order.quantity,order.limitPrice,state.name,order.createdAt,updatedAt))
 }
 suspend fun openOrders():List<PaperOrderEntity> = dao.openOrders()
}
