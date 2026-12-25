package com.aitradx.market
enum class IntegrityKind { INVALID,DUPLICATE,OUT_OF_ORDER,GAP,OPEN_CANDLE }
data class IntegrityFinding(val kind:IntegrityKind,val timestamp:Long,val detail:String)
class IntegrityInspector(private val intervalMillis:Long) {
 init { require(intervalMillis>0) }
 fun inspect(items:List<Candle>):List<IntegrityFinding> {
  val out=mutableListOf<IntegrityFinding>(); val seen=hashSetOf<Long>(); var prev:Candle?=null
  items.forEach { c ->
   CandleValidator.validate(c).forEach { out+=IntegrityFinding(IntegrityKind.INVALID,c.openTime,"${it.field}: ${it.reason}") }
   if(!seen.add(c.openTime)) out+=IntegrityFinding(IntegrityKind.DUPLICATE,c.openTime,"duplicate candle")
   prev?.let { p ->
    if(c.openTime<p.openTime) out+=IntegrityFinding(IntegrityKind.OUT_OF_ORDER,c.openTime,"not chronological")
    if(c.openTime>p.openTime+intervalMillis) out+=IntegrityFinding(IntegrityKind.GAP,p.openTime+intervalMillis,"authoritative backfill required")
   }
   if(!c.isClosed) out+=IntegrityFinding(IntegrityKind.OPEN_CANDLE,c.openTime,"candle is incomplete")
   prev=c
  }
  return out
 }
}
