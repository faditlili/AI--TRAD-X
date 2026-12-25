package com.aitradx.model
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class ModelMemoryArbiterTest {
 @Test fun rejectsWhenReserveCannotBeMet(){ assertFalse(ModelMemoryArbiter().decide(256L*1024*1024,100L*1024*1024,true).allowed) }
 @Test fun allowsSmallModelWithinBudget(){ assertTrue(ModelMemoryArbiter(0).decide(1024,512,true).allowed) }
}
