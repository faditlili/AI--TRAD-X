package com.aitradx.market
data class ClockSkew(val localTime:Long,val exchangeTime:Long) {
 init { require(localTime>=0 && exchangeTime>=0) }
 val offsetMillis:Long get()=exchangeTime-localTime
 val absoluteOffsetMillis:Long get()=kotlin.math.abs(offsetMillis)
}
