package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
class ReconnectPolicyTest { @Test fun capsExponentialDelay(){ val p=ReconnectPolicy(5,100,500,2.0); assertEquals(500,p.delay(5)) } }
