package com.aitradx.market
data class Candle(val symbol:String,val interval:String,val openTime:Long,val closeTime:Long,
 val open:Double,val high:Double,val low:Double,val close:Double,val volume:Double,
 val isClosed:Boolean,val source:String)
