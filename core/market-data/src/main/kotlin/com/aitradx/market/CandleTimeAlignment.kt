package com.aitradx.market
object CandleTimeAlignment {
 fun isAligned(openTime:Long,interval:CandleInterval):Boolean = openTime>=0 && openTime%interval.durationMillis==0L
 fun floor(timestamp:Long,interval:CandleInterval):Long { require(timestamp>=0); return timestamp/interval.durationMillis*interval.durationMillis }
}
