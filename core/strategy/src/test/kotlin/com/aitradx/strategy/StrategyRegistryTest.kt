package com.aitradx.strategy
import kotlin.test.Test
import kotlin.test.assertNotNull
class StrategyRegistryTest {
 @Test fun resolvesRegisteredStrategy(){ val d=StrategyDescriptor("ma","MA",1,true,"moving average"); assertNotNull(StrategyRegistry(mapOf(d to MovingAverageCross(2,4))).resolve("ma")) }
}
