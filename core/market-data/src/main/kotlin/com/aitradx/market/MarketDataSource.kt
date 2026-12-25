package com.aitradx.market
interface MarketDataSource {
 val sourceId:String
 fun connect()
 fun subscribe(symbols:Set<MarketSymbol>,intervals:Set<CandleInterval>)
 fun disconnect()
}
