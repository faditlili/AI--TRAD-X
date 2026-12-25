package com.aitradx.trading
import kotlin.test.Test
import kotlin.test.assertEquals
class FeeScheduleTest { @Test fun computesTakerFee(){ assertEquals(1.0,FeeSchedule(0.0001,0.001).fee(1000.0,false)) } }
