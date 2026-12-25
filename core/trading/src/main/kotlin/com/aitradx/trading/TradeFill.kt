package com.aitradx.trading
data class TradeFill(val fillId:String,val orderId:String,val quantity:Double,val price:Double,val fee:Double,val timestamp:Long) {
 init { require(fillId.isNotBlank() && orderId.isNotBlank()); require(quantity.isFinite() && quantity>0 && price.isFinite() && price>0 && fee.isFinite() && fee>=0 && timestamp>=0) }
}
