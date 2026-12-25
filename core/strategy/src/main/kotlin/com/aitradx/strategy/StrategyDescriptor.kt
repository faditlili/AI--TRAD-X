package com.aitradx.strategy
data class StrategyDescriptor(val id:String,val name:String,val version:Int,val requiresClosedCandles:Boolean=true,val description:String) {
 init { require(id.isNotBlank() && name.isNotBlank() && version>0 && description.isNotBlank()) }
}
