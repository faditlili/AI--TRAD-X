package com.aitradx.trading
enum class PositionSide { LONG,SHORT }
data class Position(val id:String,val symbol:String,val side:PositionSide,val quantity:Double,val entryPrice:Double,val openedAt:Long) {
 init { require(id.isNotBlank() && symbol.isNotBlank()); require(quantity.isFinite() && quantity>0); require(entryPrice.isFinite() && entryPrice>0); require(openedAt>=0) }
}
