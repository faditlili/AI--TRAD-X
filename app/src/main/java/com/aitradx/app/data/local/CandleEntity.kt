package com.aitradx.app.data.local
import androidx.room3.Entity
import androidx.room3.Index
@Entity(tableName="candles",primaryKeys=["symbol","interval","openTime"],indices=[Index(value=["symbol","interval","openTime"])])
data class CandleEntity(
 val symbol:String,val interval:String,val openTime:Long,val closeTime:Long,
 val open:Double,val high:Double,val low:Double,val close:Double,val volume:Double,
 val isClosed:Boolean,val source:String,val receivedAt:Long,
 val openDecimal:String?=null,val highDecimal:String?=null,val lowDecimal:String?=null,
 val closeDecimal:String?=null,val volumeDecimal:String?=null
)
