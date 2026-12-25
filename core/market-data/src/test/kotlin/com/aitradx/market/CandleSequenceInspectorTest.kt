package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertTrue
class CandleSequenceInspectorTest {
 private fun c(t:Long,closed:Boolean=true)=Candle("X","1m",t,t+59_999,10.0,11.0,9.0,10.0,1.0,closed,"test")
 @Test fun detectsOpenCandle(){ assertTrue(IntegrityInspector(60_000).inspect(listOf(c(0,false))).any{it.kind==IntegrityKind.OPEN_CANDLE}) }
 @Test fun detectsOutOfOrderSequence(){ assertTrue(IntegrityInspector(60_000).inspect(listOf(c(60_000),c(0))).any{it.kind==IntegrityKind.OUT_OF_ORDER}) }
}
