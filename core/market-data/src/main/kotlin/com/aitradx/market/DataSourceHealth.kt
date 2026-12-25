package com.aitradx.market
data class DataSourceHealth(val sourceId:String,val connected:Boolean,val lastMessageAt:Long?,val reconnectCount:Int,val lastErrorCode:String?) {
 init { require(sourceId.isNotBlank() && (lastMessageAt==null || lastMessageAt>=0) && reconnectCount>=0) }
}
