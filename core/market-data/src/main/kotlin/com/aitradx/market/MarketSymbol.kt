package com.aitradx.market
@JvmInline value class MarketSymbol(val value:String) {
 init { require(value.matches(Regex("[A-Z0-9]{2,30}"))) }
}
