package com.aitradx.trading
data class FundingPayment(val symbol:String,val positionSide:PositionSide,val notional:Double,val fundingRate:Double,val settledAt:Long) {
 init { require(symbol.isNotBlank() && notional.isFinite() && notional>=0 && fundingRate.isFinite() && settledAt>=0) }
 val amount:Double get()=notional*fundingRate*(if(positionSide==PositionSide.LONG) -1 else 1)
}
