package com.aitradx.device
data class RuntimeBudget(val maxModelMemoryBytes:Long,val allowGpu:Boolean,val pauseBackgroundInference:Boolean) {
 init { require(maxModelMemoryBytes>=0) }
 companion object {
  fun conservative(availableMemoryBytes:Long,thermalStatus:Int):RuntimeBudget {
   val hot=thermalStatus>=4
   val budget=(availableMemoryBytes.coerceAtLeast(0L)*0.35).toLong()
   return RuntimeBudget(if(hot) budget/2 else budget,allowGpu=!hot,pauseBackgroundInference=hot)
  }
 }
}
