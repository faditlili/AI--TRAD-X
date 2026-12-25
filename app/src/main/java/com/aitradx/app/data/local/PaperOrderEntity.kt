package com.aitradx.app.data.local
import androidx.room3.Entity
import androidx.room3.Index
@Entity(tableName="paper_orders",indices=[Index(value=["symbol","createdAt"])])
data class PaperOrderEntity(
 @androidx.room3.PrimaryKey val id:String,
 val symbol:String,val side:String,val quantity:Double,val limitPrice:Double?,
 val state:String,val createdAt:Long,val updatedAt:Long
)
