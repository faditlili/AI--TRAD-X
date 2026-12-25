package com.aitradx.trading
data class FeeSchedule(val makerRate:Double,val takerRate:Double) {
 init { require(makerRate.isFinite() && takerRate.isFinite() && makerRate>=0 && takerRate>=0) }
 fun fee(notional:Double,isMaker:Boolean):Double { require(notional.isFinite() && notional>=0); return notional*(if(isMaker) makerRate else takerRate) }
}
