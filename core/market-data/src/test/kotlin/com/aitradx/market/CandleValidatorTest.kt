package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse
class CandleValidatorTest {
 private fun candle()=Candle("BTCUSDT","1m",0,59_999,10.0,12.0,9.0,11.0,4.0,true,"fixture")
 @Test fun acceptsValidCandle(){ assertTrue(CandleValidator.validate(candle()).isEmpty()) }
 @Test fun rejectsInconsistentHigh(){ assertFalse(CandleValidator.validate(candle().copy(high=10.5)).isEmpty()) }
 @Test fun rejectsNegativeVolume(){ assertFalse(CandleValidator.validate(candle().copy(volume=-1.0)).isEmpty()) }
}
