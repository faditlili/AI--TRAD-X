package com.aitradx.market
object BackfillWindowPlanner {
 fun split(fromInclusive:Long,toExclusive:Long,interval:CandleInterval,maxCandles:Int):List<LongRange> {
  require(fromInclusive>=0 && toExclusive>fromInclusive && maxCandles>0)
  val step=interval.durationMillis
  val maxSpan=step*maxCandles
  val ranges=mutableListOf<LongRange>()
  var cursor=fromInclusive
  while(cursor<toExclusive) {
   val end=(cursor+maxSpan).coerceAtMost(toExclusive)
   ranges += cursor until end
   cursor=end
  }
  return ranges
 }
}
