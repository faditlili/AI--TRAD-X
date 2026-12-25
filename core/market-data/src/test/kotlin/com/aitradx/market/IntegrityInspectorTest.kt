package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertTrue
class IntegrityInspectorTest {
 private fun c(t:Long)=Candle("BTCUSDT","1m",t,t+59_999,10.0,11.0,9.0,10.5,1.0,true,"test")
 @Test fun detectsGapWithoutSynthesizingData(){
  val result=IntegrityInspector(60_000).inspect(listOf(c(0),c(120_000)))
  assertTrue(result.any{it.kind==IntegrityKind.GAP})
 }
 @Test fun detectsDuplicateTimestamp(){
  val result=IntegrityInspector(60_000).inspect(listOf(c(0),c(0)))
  assertTrue(result.any{it.kind==IntegrityKind.DUPLICATE})
 }
}
