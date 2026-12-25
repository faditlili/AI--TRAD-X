package com.aitradx.trading
import kotlin.test.Test
import kotlin.test.assertEquals
class FundingPaymentTest {
 @Test fun positiveFundingDebitsLongAndCreditsShort(){
  val long=FundingPayment("BTCUSDT",PositionSide.LONG,1000.0,0.001,1)
  val short=FundingPayment("BTCUSDT",PositionSide.SHORT,1000.0,0.001,1)
  assertEquals(-1.0,long.amount); assertEquals(1.0,short.amount)
 }
}
