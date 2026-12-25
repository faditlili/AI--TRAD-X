package com.aitradx.device
import kotlin.test.Test
import kotlin.test.assertEquals
class NetworkTrustClassifierTest {
 @Test fun doesNotTrustUnvalidatedWifi(){ assertEquals(NetworkTrust.UNVALIDATED,NetworkTrustClassifier.classify(true,true,false)) }
}
