package com.aitradx.app.data.local
import androidx.room3.Entity
@Entity(tableName="market_checkpoints",primaryKeys=["symbol","interval"])
data class MarketCheckpointEntity(val symbol:String,val interval:String,val lastClosedOpenTime:Long,val updatedAt:Long)
