package com.aitradx.market
data class PriceTick(val symbol:MarketSymbol,val price:Double,val quantity:Double,val eventTime:Long,val source:String) {
 init { require(price.isFinite() && price>0); require(quantity.isFinite() && quantity>=0); require(eventTime>=0); require(source.isNotBlank()) }
}
