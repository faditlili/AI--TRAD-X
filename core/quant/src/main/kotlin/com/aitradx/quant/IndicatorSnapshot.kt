package com.aitradx.quant
data class IndicatorValue(val name:String,val value:Double?,val calculatedAt:Long,val inputCount:Int,val valid:Boolean) {
 init { require(name.isNotBlank() && calculatedAt>=0 && inputCount>=0); require(value==null || value.isFinite()) }
}
