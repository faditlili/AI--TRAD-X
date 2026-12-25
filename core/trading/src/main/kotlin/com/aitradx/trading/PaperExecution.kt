package com.aitradx.trading
data class PaperFill(val orderId:String,val quantity:Double,val price:Double,val fee:Double,val filledAt:Long)
class PaperExecution(private val feeRate:Double) {
 init { require(feeRate>=0 && feeRate.isFinite()) }
 fun fill(order:PaperOrder,marketPrice:Double,now:Long):PaperFill {
  require(marketPrice.isFinite() && marketPrice>0)
  val price=order.limitPrice?.let { if(order.side==OrderSide.BUY) minOf(it,marketPrice) else maxOf(it,marketPrice) } ?: marketPrice
  return PaperFill(order.id,order.quantity,price,order.quantity*price*feeRate,now)
 }
}
