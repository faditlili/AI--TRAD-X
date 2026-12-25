package com.aitradx.market
enum class CandleInterval(val wireValue:String,val durationMillis:Long) {
 S1("1s",1_000),M1("1m",60_000),M3("3m",180_000),M5("5m",300_000),M15("15m",900_000),M30("30m",1_800_000),
 H1("1h",3_600_000),H2("2h",7_200_000),H4("4h",14_400_000),H6("6h",21_600_000),H8("8h",28_800_000),
 H12("12h",43_200_000),D1("1d",86_400_000),D3("3d",259_200_000),W1("1w",604_800_000)
 ;
 companion object { fun fromWire(value:String):CandleInterval?=entries.firstOrNull{it.wireValue==value} }
}
