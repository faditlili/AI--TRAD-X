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

class BinanceHttpException(val statusCode:Int,val retryAfter:String?):IllegalStateException("Binance HTTP status $statusCode")

/** Public market-data REST client. No API key is required or accepted here. */
class BinanceRestClient(
    private val client:OkHttpClient=OkHttpClient.Builder()
        .connectTimeout(10,TimeUnit.SECONDS)
        .readTimeout(20,TimeUnit.SECONDS)
        .callTimeout(25,TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
    private val nowMillis:()->Long=System::currentTimeMillis
) {
    fun klines(symbol:MarketSymbol,interval:CandleInterval,startTime:Long?=null,endTime:Long?=null,limit:Int=500):List<Candle> {
        require(limit in 1..1000)
        require(startTime==null || startTime>=0)
        require(endTime==null || endTime>=0)
        require(startTime==null || endTime==null || endTime>=startTime)
        val url=HttpUrl.Builder().scheme("https").host("api.binance.com")
            .addPathSegments("api/v3/klines")
            .addQueryParameter("symbol",symbol.value)
            .addQueryParameter("interval",interval.wireValue)
            .addQueryParameter("limit",limit.toString())
            .apply { startTime?.let{addQueryParameter("startTime",it.toString())}; endTime?.let{addQueryParameter("endTime",it.toString())} }
            .build()
        val request=Request.Builder().url(url).header("Accept","application/json").get().build()
        client.newCall(request).execute().use { response ->
            if(!response.isSuccessful) throw BinanceHttpException(response.code,response.header("Retry-After"))
            val body=response.body?.string() ?: error("empty market-data response")
            val rows=org.json.JSONArray(body)
            val now=nowMillis()
            return (0 until rows.length()).map { index ->
                val row=rows.getJSONArray(index)
                val event=BinanceKlineEvent(
                    symbol.value,interval.wireValue,row.getLong(0),row.getLong(6),
                    row.getString(1),row.getString(2),row.getString(3),row.getString(4),row.getString(5),
                    row.getLong(6)<now
                )
                when(val mapped=BinanceKlineMapper.map(event)) {
                    is CandleMappingResult.Accepted -> mapped.candle
                    is CandleMappingResult.Rejected -> error("invalid Binance candle: ${mapped.reasons.joinToString()}")
                }
            }
        }
    }
}
