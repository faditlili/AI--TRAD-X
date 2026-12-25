package com.aitradx.market
data class DataViolation(val field:String,val reason:String)
object CandleValidator {
 fun validate(c:Candle):List<DataViolation> = buildList {
  if(c.symbol.isBlank()) add(DataViolation("symbol","blank"))
  if(CandleInterval.fromWire(c.interval)==null) add(DataViolation("interval","unsupported interval"))
  if(c.openTime<0 || c.closeTime<c.openTime) add(DataViolation("time","invalid range"))
  val p=listOf(c.open,c.high,c.low,c.close)
  if(p.any{!it.isFinite() || it<=0.0}) add(DataViolation("ohlc","prices must be finite and positive"))
  if(c.high<maxOf(c.open,c.close,c.low)) add(DataViolation("high","inconsistent OHLC"))
  if(c.low>minOf(c.open,c.close,c.high)) add(DataViolation("low","inconsistent OHLC"))
  if(!c.volume.isFinite() || c.volume<0) add(DataViolation("volume","invalid volume"))
  if(c.source.isBlank()) add(DataViolation("source","provenance required"))
 }
}
