package com.aitradx.market
data class CandleBatch(val symbol:MarketSymbol,val interval:CandleInterval,val candles:List<Candle>,val receivedAt:Long,val source:String) {
 init { require(receivedAt>=0 && source.isNotBlank()); require(candles.all{it.symbol==symbol.value && it.interval==interval.wireValue}) }
}
