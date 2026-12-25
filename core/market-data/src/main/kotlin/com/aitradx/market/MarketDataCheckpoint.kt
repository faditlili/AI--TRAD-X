package com.aitradx.market
data class MarketDataCheckpoint(val symbol:MarketSymbol,val interval:CandleInterval,val lastClosedOpenTime:Long,val updatedAt:Long) {
 init { require(lastClosedOpenTime>=0 && updatedAt>=0) }
}
