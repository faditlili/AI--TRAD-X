package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertFailsWith
class MarketDataCheckpointTest { @Test fun rejectsNegativeCheckpoint(){ assertFailsWith<IllegalArgumentException>{MarketDataCheckpoint(MarketSymbol("BTCUSDT"),CandleInterval.M1,-1,1)} } }
