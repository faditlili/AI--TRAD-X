package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
class ProviderRouterTest {
 @Test fun remoteDisabledByDefault(){ assertNull(ProviderRouter(ProviderSelectionPolicy()).select(emptyList(),emptyList())) }
 @Test fun selectsHealthyProvider(){
  val p=ProviderConfig("p1","https://example.com","model",true,5000)
  val h=ProviderHealth("p1",ProviderAvailability.HEALTHY,1,1000,0.01)
  assertEquals(p,ProviderRouter(ProviderSelectionPolicy(allowRemote=true)).select(listOf(p),listOf(h)))
 }
}
