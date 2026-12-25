package com.aitradx.trading
data class PositionMark(val positionId:String,val markPrice:Double,val unrealizedPnl:Double,val observedAt:Long) {
 init { require(positionId.isNotBlank() && markPrice.isFinite() && markPrice>0 && unrealizedPnl.isFinite() && observedAt>=0) }
}
