package com.aitradx.device
import kotlin.test.Test
import kotlin.test.assertFalse
class ModelSchedulingPolicyTest {
 @Test fun pausesOnSevereThermalState(){
  val snapshot=DeviceSnapshot(1,2_000_000_000,4_000_000_000,3,50,false,setOf(NetworkTransport.WIFI),true)
  assertFalse(ModelSchedulingPolicy().mayStart(snapshot,false))
 }
}
