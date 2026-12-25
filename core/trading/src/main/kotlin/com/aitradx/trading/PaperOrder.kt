package com.aitradx.trading
enum class OrderSide { BUY, SELL }
enum class OrderState { CREATED, VALIDATED, REJECTED, FILLED, CANCELLED }
data class PaperOrder(val id:String,val symbol:String,val side:OrderSide,val quantity:Double,
 val limitPrice:Double?,val createdAt:Long) {
 init { require(id.isNotBlank() && symbol.isNotBlank()); require(quantity.isFinite() && quantity>0)
  require(limitPrice==null || (limitPrice.isFinite() && limitPrice>0)) }
}
