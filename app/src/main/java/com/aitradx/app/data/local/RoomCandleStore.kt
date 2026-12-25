package com.aitradx.app.data.local
import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleValidator
import com.aitradx.market.HistoricalCandleStore
import com.aitradx.market.MarketSymbol
class RoomCandleStore(private val dao:MarketDao):HistoricalCandleStore {
 override suspend fun read(symbol:MarketSymbol,interval:CandleInterval,fromInclusive:Long,toExclusive:Long):List<Candle> {
  require(fromInclusive>=0 && toExclusive>fromInclusive)
  return dao.candlesRange(symbol.value,interval.wireValue,fromInclusive,toExclusive).map{it.toDomain()}
 }
 override suspend fun appendValidated(candles:List<Candle>) {
  require(candles.all{CandleValidator.validate(it).isEmpty()}) { "invalid candle batch rejected" }
  dao.upsertCandles(candles.map{it.toEntity()})
 }
 private fun Candle.toEntity()=CandleEntity(symbol,interval,openTime,closeTime,open,high,low,close,volume,isClosed,source,System.currentTimeMillis(),openDecimal,highDecimal,lowDecimal,closeDecimal,volumeDecimal)
 private fun CandleEntity.toDomain()=Candle(symbol,interval,openTime,closeTime,open,high,low,close,volume,isClosed,source,openDecimal,highDecimal,lowDecimal,closeDecimal,volumeDecimal)
}
