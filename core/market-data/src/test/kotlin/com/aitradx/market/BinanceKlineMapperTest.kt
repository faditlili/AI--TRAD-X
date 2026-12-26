package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
class BinanceKlineMapperTest {
 @Test fun preservesClosedFlag(){ val e=BinanceKlineEvent("BTCUSDT","1m",0,59999,"10","12","9","11","2",false); val mapped=BinanceKlineMapper.map(e); assertEquals(false,assertIs<CandleMappingResult.Accepted>(mapped).candle.isClosed) }
 @Test fun rejectsMalformedNumbers(){ val e=BinanceKlineEvent("BTCUSDT","1m",0,59999,"bad","12","9","11","2",true); assertIs<CandleMappingResult.Rejected>(BinanceKlineMapper.map(e)) }
 @Test fun preservesOriginalExchangeDecimalStrings() {
  val e=BinanceKlineEvent("BTCUSDT","1m",0,59999,"0.123456789123456789","0.123456789123456790","0.123456789123456788","0.123456789123456789","1.000000000000000001",true)
  val candle=assertIs<CandleMappingResult.Accepted>(BinanceKlineMapper.map(e)).candle
  assertEquals("0.123456789123456789",candle.openDecimal)
  assertEquals("0.123456789123456790",candle.highDecimal)
  assertEquals("1.000000000000000001",candle.volumeDecimal)
 }

}
