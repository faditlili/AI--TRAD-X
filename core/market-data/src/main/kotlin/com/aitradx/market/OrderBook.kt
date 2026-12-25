package com.aitradx.market
data class OrderBookLevel(val price:Double,val quantity:Double) {
 init { require(price.isFinite() && price>0); require(quantity.isFinite() && quantity>=0) }
}
data class OrderBookSnapshot(val symbol:MarketSymbol,val eventTime:Long,val bids:List<OrderBookLevel>,val asks:List<OrderBookLevel>,val source:String) {
 init {
  require(eventTime>=0 && source.isNotBlank())
  require(bids.zipWithNext().all{(a,b)->a.price>=b.price})
  require(asks.zipWithNext().all{(a,b)->a.price<=b.price})
 }
}
