package com.aitradx.market
data class BinanceKlineEvent(val symbol:String,val interval:String,val openTime:Long,val closeTime:Long,val open:String,val high:String,val low:String,val close:String,val volume:String,val closed:Boolean)
