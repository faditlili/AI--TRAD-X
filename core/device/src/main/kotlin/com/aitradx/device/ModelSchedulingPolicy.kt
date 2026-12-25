package com.aitradx.device
data class ModelSchedulingPolicy(val maxConcurrentHeavyModels:Int=1,val pauseOnBatterySaver:Boolean=true,val minimumFreeMemoryBytes:Long=512L*1024*1024) {
 init { require(maxConcurrentHeavyModels in 1..2 && minimumFreeMemoryBytes>=0) }
 fun mayStart(snapshot:DeviceSnapshot,powerSaveMode:Boolean):Boolean {
  if(snapshot.availableMemoryBytes==null || snapshot.availableMemoryBytes<minimumFreeMemoryBytes) return false
  if(pauseOnBatterySaver && powerSaveMode) return false
  if((snapshot.thermalStatus?:0)>=3) return false
  return true
 }
}
