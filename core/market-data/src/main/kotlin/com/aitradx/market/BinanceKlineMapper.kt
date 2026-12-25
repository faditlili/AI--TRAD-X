package com.aitradx.market
object BinanceKlineMapper {
 fun map(event:BinanceKlineEvent):CandleMappingResult {
  if(runCatching{MarketSymbol(event.symbol)}.isFailure) return CandleMappingResult.Rejected(listOf("invalid market symbol"))
  if(CandleInterval.fromWire(event.interval)==null) return CandleMappingResult.Rejected(listOf("unsupported interval"))
  val open=event.open.toDoubleOrNull(); val high=event.high.toDoubleOrNull()
  val low=event.low.toDoubleOrNull(); val close=event.close.toDoubleOrNull(); val volume=event.volume.toDoubleOrNull()
  if(open==null || high==null || low==null || close==null || volume==null) return CandleMappingResult.Rejected(listOf("non-numeric kline field"))
  val candle=Candle(event.symbol,event.interval,event.openTime,event.closeTime,open,high,low,close,volume,event.closed,"binance")
  val errors=CandleValidator.validate(candle).map{"${it.field}: ${it.reason}"}
  return if(errors.isEmpty()) CandleMappingResult.Accepted(candle) else CandleMappingResult.Rejected(errors)
 }
}
