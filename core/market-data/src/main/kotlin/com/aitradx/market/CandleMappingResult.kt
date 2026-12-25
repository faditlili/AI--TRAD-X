package com.aitradx.market
sealed interface CandleMappingResult {
 data class Accepted(val candle:Candle):CandleMappingResult
 data class Rejected(val reasons:List<String>):CandleMappingResult
}
