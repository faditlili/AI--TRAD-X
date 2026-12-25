package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class VolumeProfileTest { @Test fun preservesTotalVolume(){ val c=listOf(Candle("X","1m",0,1,10.0,12.0,8.0,11.0,3.0,true,"test")); assertEquals(3.0,VolumeProfile.calculate(c,4).sumOf{it.volume}) } }
