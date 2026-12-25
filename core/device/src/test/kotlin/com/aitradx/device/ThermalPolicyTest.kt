package com.aitradx.device
import kotlin.test.Test
import kotlin.test.assertEquals
class ThermalPolicyTest { @Test fun severeThermalStateUnloadsHeavyModel(){ assertEquals(ThermalAction.UNLOAD_HEAVY_MODEL,ThermalPolicy.action(4)) } }
