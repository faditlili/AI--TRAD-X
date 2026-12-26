package com.aitradx.app.network

import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.ClosedCandlePageSource
import com.aitradx.market.MarketSymbol

/** Bridges the app's exchange REST client to the platform-independent sync coordinator. */
class BinanceClosedCandlePageSource(
    private val restClient: BinanceRestClient
) : ClosedCandlePageSource {
    override fun fetch(
        symbol: MarketSymbol,
        interval: CandleInterval,
        startTimeInclusive: Long,
        endTimeInclusive: Long,
        limit: Int
    ): List<Candle> = restClient.klines(
        symbol = symbol,
        interval = interval,
        startTime = startTimeInclusive,
        endTime = endTimeInclusive,
        limit = limit
    )
}
