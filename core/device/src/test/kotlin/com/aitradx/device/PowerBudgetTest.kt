package com.aitradx.device
import kotlin.test.Test
import kotlin.test.assertFalse
class PowerBudgetTest { @Test fun batterySaverDisablesHeavyInference(){ assertFalse(PowerBudget(80,false,true).allowHeavyInference()) } }
