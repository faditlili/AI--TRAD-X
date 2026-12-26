package com.aitradx.app.network

import com.aitradx.market.BinanceKlineEvent
import com.aitradx.market.BinanceKlineMapper
import com.aitradx.market.CandleMappingResult
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketSymbol
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

interface BinanceStreamListener {
    fun onConnected()
    fun onCandle(result: CandleMappingResult)
    fun onDisconnected(code: Int, reason: String)
    fun onFailure(error: Throwable, httpCode: Int?)
}

/** One read-only public market-data stream. The owner controls lifecycle and reconnect policy. */
class BinanceWebSocketSession(
    private val client: OkHttpClient,
    private val symbol: MarketSymbol,
    private val interval: CandleInterval,
    private val listener: BinanceStreamListener
) {
    private var socket: WebSocket? = null

    @Synchronized
    fun connect() {
        if (socket != null) return
        val stream = "${symbol.value.lowercase()}@kline_${interval.wireValue}"
        val url = "wss://data-stream.binance.vision:443/ws/$stream"
        val request = Request.Builder().url(url).build()
        val wsClient = client.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
        socket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                runCatching(listener::onConnected).onFailure { listener.onFailure(it, response.code) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val root = org.json.JSONObject(text)
                    val k = root.getJSONObject("k")
                    val event = BinanceKlineEvent(
                        k.getString("s"),
                        k.getString("i"),
                        k.getLong("t"),
                        k.getLong("T"),
                        k.getString("o"),
                        k.getString("h"),
                        k.getString("l"),
                        k.getString("c"),
                        k.getString("v"),
                        k.getBoolean("x")
                    )
                    BinanceKlineMapper.map(event)
                }.onSuccess { result ->
                    runCatching { listener.onCandle(result) }
                        .onFailure { listener.onFailure(it, null) }
                }.onFailure { listener.onFailure(it, null) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                synchronized(this@BinanceWebSocketSession) { socket = null }
                runCatching { listener.onDisconnected(code, reason) }
                    .onFailure { listener.onFailure(it, null) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                synchronized(this@BinanceWebSocketSession) { socket = null }
                runCatching { listener.onFailure(t, response?.code) }
            }
        })
    }

    @Synchronized
    fun close() {
        val current = socket ?: return
        socket = null
        current.close(1000, "user requested disconnect")
    }
}
