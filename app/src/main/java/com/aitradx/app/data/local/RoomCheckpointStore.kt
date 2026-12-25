package com.aitradx.app.data.local
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketDataCheckpoint
import com.aitradx.market.MarketDataCheckpointStore
import com.aitradx.market.MarketSymbol
class RoomCheckpointStore(private val dao:MarketDao):MarketDataCheckpointStore {
 override suspend fun load(symbol:MarketSymbol,interval:CandleInterval):MarketDataCheckpoint? {
  val last=dao.lastClosedOpenTime(symbol.value,interval.wireValue) ?: return null
  return MarketDataCheckpoint(symbol,interval,last,System.currentTimeMillis())
 }
 override suspend fun save(checkpoint:MarketDataCheckpoint) {
  dao.saveCheckpoint(MarketCheckpointEntity(checkpoint.symbol.value,checkpoint.interval.wireValue,checkpoint.lastClosedOpenTime,checkpoint.updatedAt))
 }
}
