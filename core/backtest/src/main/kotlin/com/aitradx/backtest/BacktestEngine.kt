package com.aitradx.backtest
import com.aitradx.market.Candle
import com.aitradx.market.CandleValidator
import com.aitradx.strategy.Strategy
import com.aitradx.strategy.StrategyContext
data class BacktestStep(val timestamp:Long,val signalDirection:String,val confidence:Double)
data class BacktestRun(val symbol:String,val steps:List<BacktestStep>)
class BacktestEngine {
 fun replay(candles:List<Candle>,strategy:Strategy):BacktestRun {
  require(candles.isNotEmpty())
  val symbol=candles.first().symbol
  require(candles.all{it.symbol==symbol && it.isClosed && CandleValidator.validate(it).isEmpty()}) { "backtest requires valid closed candles for one symbol" }
  require(candles.zipWithNext().all{(a,b)->b.openTime>a.openTime}) { "candles must be strictly chronological and unique" }
  val steps=candles.indices.mapNotNull { index ->
   if(index==0) null else {
    val prefix=candles.take(index+1)
    val result=strategy.evaluate(StrategyContext(symbol,prefix,candles[index].closeTime))
    BacktestStep(candles[index].closeTime,result.direction.name,result.confidence)
   }
  }
  return BacktestRun(symbol,steps)
 }
}
