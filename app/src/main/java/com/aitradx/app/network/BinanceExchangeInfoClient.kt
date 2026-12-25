package com.aitradx.app.network

import com.aitradx.market.ExchangeInfoSnapshot
import com.aitradx.market.MarketSymbol
import com.aitradx.market.NotionalRule
import com.aitradx.market.PercentPriceBySideRule
import com.aitradx.market.PercentPriceRule
import com.aitradx.market.PriceRule
import com.aitradx.market.QuantityRule
import com.aitradx.market.SymbolTradingRules
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

/**
 * Public, unauthenticated Binance Spot exchangeInfo client.
 * Caches rules in memory only; callers must require a fresh snapshot before
 * any order validation. This client does not submit or sign orders.
 */
class BinanceExchangeInfoClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val cacheMaxAgeMillis: Long = 15 * 60 * 1000L
) {
    @Volatile private var cached: ExchangeInfoSnapshot? = null

    init { require(cacheMaxAgeMillis > 0) }

    @Synchronized
    fun get(forceRefresh: Boolean = false): ExchangeInfoSnapshot {
        val now = nowMillis()
        val previous = cached
        if (!forceRefresh && previous != null && previous.isFresh(now, cacheMaxAgeMillis)) return previous

        val url = HttpUrl.Builder().scheme("https").host("api.binance.com")
            .addPathSegments("api/v3/exchangeInfo").build()
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        val snapshot = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw BinanceHttpException(response.code, response.header("Retry-After"))
            val body = response.body?.string() ?: error("empty Binance exchangeInfo response")
            parse(JSONObject(body), nowMillis())
        }
        cached = snapshot
        return snapshot
    }

    private fun parse(root: JSONObject, fetchedAt: Long): ExchangeInfoSnapshot {
        val symbolsJson = root.getJSONArray("symbols")
        val symbols = LinkedHashMap<String, SymbolTradingRules>()
        for (i in 0 until symbolsJson.length()) {
            val item = symbolsJson.getJSONObject(i)
            val symbolText = item.getString("symbol")
            val symbol = MarketSymbol(symbolText)
            val filters = item.optJSONArray("filters")
                ?: error("exchangeInfo omitted filters for $symbolText")
            val byType = LinkedHashMap<String, JSONObject>()
            for (j in 0 until filters.length()) {
                val filter = filters.getJSONObject(j)
                val filterType = filter.getString("filterType")
                require(!byType.containsKey(filterType)) {
                    "duplicate exchange filter $filterType for $symbolText"
                }
                byType[filterType] = filter
            }

            fun decimal(obj: JSONObject, key: String): BigDecimal =
                BigDecimal(obj.getString(key))
            fun optionalDecimal(obj: JSONObject, key: String): BigDecimal? =
                if (!obj.has(key) || obj.isNull(key)) null else decimal(obj, key)
            fun quantity(type: String): QuantityRule? = byType[type]?.let {
                QuantityRule(decimal(it, "minQty"), decimal(it, "maxQty"), decimal(it, "stepSize"))
            }

            val price = byType["PRICE_FILTER"]?.let {
                PriceRule(decimal(it, "minPrice"), decimal(it, "maxPrice"), decimal(it, "tickSize"))
            }
            val minNotional = byType["MIN_NOTIONAL"]?.let {
                NotionalRule(decimal(it, "minNotional"), null, it.optBoolean("applyToMarket", false), false)
            }
            val notional = byType["NOTIONAL"]?.let {
                NotionalRule(
                    optionalDecimal(it, "minNotional"), optionalDecimal(it, "maxNotional"),
                    it.optBoolean("applyMinToMarket", false), it.optBoolean("applyMaxToMarket", false)
                )
            }
            val percentPrice = byType["PERCENT_PRICE"]?.let {
                PercentPriceRule(decimal(it, "multiplierDown"), decimal(it, "multiplierUp"))
            }
            val percentBySide = byType["PERCENT_PRICE_BY_SIDE"]?.let {
                PercentPriceBySideRule(
                    decimal(it, "bidMultiplierDown"), decimal(it, "bidMultiplierUp"),
                    decimal(it, "askMultiplierDown"), decimal(it, "askMultiplierUp")
                )
            }
            val supported = setOf(
                "PRICE_FILTER", "LOT_SIZE", "MARKET_LOT_SIZE", "MIN_NOTIONAL",
                "NOTIONAL", "PERCENT_PRICE", "PERCENT_PRICE_BY_SIDE"
            )
            val rules = SymbolTradingRules(
                symbol = symbol,
                status = item.optString("status", "UNKNOWN"),
                spotTradingAllowed = item.optBoolean("isSpotTradingAllowed", false),
                price = price,
                lotSize = quantity("LOT_SIZE"),
                marketLotSize = quantity("MARKET_LOT_SIZE"),
                minNotional = minNotional,
                notional = notional,
                percentPrice = percentPrice,
                percentPriceBySide = percentBySide,
                unverifiedFilterTypes = byType.keys - supported
            )
            symbols[symbolText] = rules
        }
        return ExchangeInfoSnapshot(
            serverTime = root.getLong("serverTime"),
            fetchedAt = fetchedAt,
            symbols = symbols
        )
    }
}
