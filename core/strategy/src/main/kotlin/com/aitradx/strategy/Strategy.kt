package com.aitradx.strategy
import com.aitradx.market.Candle
data class StrategyContext(val symbol:String,val candles:List<Candle>,val nowMillis:Long)
data class StrategyEvaluation(val strategyId:String,val symbol:String,val direction:Direction,val confidence:Double,val reasons:List<String>)
enum class Direction { LONG_BIAS,SHORT_BIAS,NEUTRAL }
fun interface Strategy { fun evaluate(context:StrategyContext):StrategyEvaluation }
