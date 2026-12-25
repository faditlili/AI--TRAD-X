package com.aitradx.device
data class DeviceCapability(val abi:String,val supportsVulkan:Boolean,val supportsNpu:Boolean,val totalRamBytes:Long,val apiLevel:Int) {
 init { require(abi.isNotBlank() && totalRamBytes>0 && apiLevel>=26) }
}
