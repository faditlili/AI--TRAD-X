package com.aitradx.market
data class BackfillRequest(val symbol:MarketSymbol,val interval:CandleInterval,val fromInclusive:Long,val toExclusive:Long,val reason:String) {
 init { require(fromInclusive>=0 && toExclusive>fromInclusive); require(reason.isNotBlank()) }
}
