package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertIs
class BinanceSymbolValidationTest {
 @Test fun rejectsMalformedSymbol(){
  val e=BinanceKlineEvent("BTC/USDT","1m",0,59999,"10","12","9","11","2",true)
  assertIs<CandleMappingResult.Rejected>(BinanceKlineMapper.map(e))
 }
}
