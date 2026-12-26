package com.aitradx.app.network

import com.aitradx.market.BinanceKlineEvent
import com.aitradx.market.BinanceKlineMapper
import com.aitradx.market.Candle
import com.aitradx.market.CandleMappingResult
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketSymbol
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class BinanceHttpException(val statusCode: Int, val retryAfter: String?) :
    IllegalStateException("Binance HTTP status $statusCode")

/**
 * Public, unauthenticated market-data REST client.
 * Uses Binance's market-data-only host and exchange server time so local
 * device clock drift cannot prematurely mark the active kline as closed.
 */
class BinanceRestClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
    private val nowMillis: () -> Long = { fetchBinanceServerTime(client) }
) {
    /** Exchange-synchronized wall clock for freshness and candle-bound calculations. */
    fun serverTimeMillis(): Long = nowMillis()

    fun klines(
        symbol: MarketSymbol,
        interval: CandleInterval,
        startTime: Long? = null,
        endTime: Long? = null,
        limit: Int = 500
    ): List<Candle> {
        require(limit in 1..1000)
        require(startTime == null || startTime >= 0)
        require(endTime == null || endTime >= 0)
        require(startTime == null || endTime == null || endTime >= startTime)

        val url = HttpUrl.Builder().scheme("https").host(MARKET_DATA_HOST)
            .addPathSegments("api/v3/klines")
            .addQueryParameter("symbol", symbol.value)
            .addQueryParameter("interval", interval.wireValue)
            .addQueryParameter("limit", limit.toString())
            .apply {
                startTime?.let { addQueryParameter("startTime", it.toString()) }
                endTime?.let { addQueryParameter("endTime", it.toString()) }
            }
            .build()
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw BinanceHttpException(response.code, response.header("Retry-After"))
            }
            response.body?.string() ?: error("empty market-data response")
        }

        // Use exchange time, not the handset wall clock, to determine kline closure.
        val exchangeNow = nowMillis()
        val rows = org.json.JSONArray(body)
        return (0 until rows.length()).map { index ->
            val row = rows.getJSONArray(index)
            val closeTime = row.getLong(6)
            val event = BinanceKlineEvent(
                symbol.value,
                interval.wireValue,
                row.getLong(0),
                closeTime,
                row.getString(1),
                row.getString(2),
                row.getString(3),
                row.getString(4),
                row.getString(5),
                closeTime < exchangeNow
            )
            when (val mapped = BinanceKlineMapper.map(event)) {
                is CandleMappingResult.Accepted -> mapped.candle
                is CandleMappingResult.Rejected ->
                    error("invalid Binance candle: ${mapped.reasons.joinToString()}")
            }
        }
    }

    companion object {
        const val MARKET_DATA_HOST = "data-api.binance.vision"
    }
}

private fun fetchBinanceServerTime(client: OkHttpClient): Long {
    val url = HttpUrl.Builder().scheme("https")
        .host(BinanceRestClient.MARKET_DATA_HOST)
        .addPathSegments("api/v3/time")
        .build()
    val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
    return client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw BinanceHttpException(response.code, response.header("Retry-After"))
        }
        val body = response.body?.string() ?: error("empty Binance server-time response")
        org.json.JSONObject(body).getLong("serverTime")
    }
}
