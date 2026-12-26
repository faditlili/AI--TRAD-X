package com.aitradx.market

import java.math.BigDecimal
import java.math.RoundingMode

data class MarketQualityPolicy(
    val maximumBookAgeMillis: Long = 2_000,
    val maximumSpreadBps: BigDecimal = BigDecimal("12"),
    val minimumBidDepthQuote: BigDecimal = BigDecimal("10000"),
    val minimumAskDepthQuote: BigDecimal = BigDecimal("10000"),
    val depthLevels: Int = 5,
    val depthBandBps: BigDecimal = BigDecimal("50")
) {
    init {
        require(maximumBookAgeMillis > 0)
        require(maximumSpreadBps >= BigDecimal.ZERO)
        require(minimumBidDepthQuote >= BigDecimal.ZERO && minimumAskDepthQuote >= BigDecimal.ZERO)
        require(depthLevels > 0 && depthBandBps >= BigDecimal.ZERO)
    }
}

data class MarketQualityDecision(
    val tradable: Boolean,
    val spreadBps: BigDecimal?,
    val bidDepthQuote: BigDecimal?,
    val askDepthQuote: BigDecimal?,
    val reasons: List<String>
)

/** Rejects stale, crossed, excessively wide or too-thin order books. */
object MarketQualityGate {
    fun evaluate(
        book: OrderBookSnapshot,
        nowMillis: Long,
        policy: MarketQualityPolicy = MarketQualityPolicy()
    ): MarketQualityDecision {
        val errors = mutableListOf<String>()
        if (nowMillis < 0 || book.eventTime > nowMillis ||
            (nowMillis >= book.eventTime && nowMillis - book.eventTime > policy.maximumBookAgeMillis)
        ) errors += "order book stale or clock invalid"
        val bid = book.bids.firstOrNull()
        val ask = book.asks.firstOrNull()
        if (bid == null || ask == null) {
            errors += "order book side missing"
            return MarketQualityDecision(false, null, null, null, errors)
        }
        val bidPrice = BigDecimal.valueOf(bid.price)
        val askPrice = BigDecimal.valueOf(ask.price)
        if (bidPrice >= askPrice) {
            errors += "crossed or locked order book"
            return MarketQualityDecision(false, null, null, null, errors)
        }
        val midpoint = bidPrice.add(askPrice).divide(BigDecimal("2"), 18, RoundingMode.HALF_EVEN)
        val spreadBps = askPrice.subtract(bidPrice).multiply(BigDecimal("10000"))
            .divide(midpoint, 8, RoundingMode.HALF_EVEN)
        if (spreadBps > policy.maximumSpreadBps) errors += "spread exceeds policy"

        val bidDepth = depth(book.bids, bidPrice, policy.depthLevels, policy.depthBandBps, bidSide = true)
        val askDepth = depth(book.asks, askPrice, policy.depthLevels, policy.depthBandBps, bidSide = false)
        if (bidDepth < policy.minimumBidDepthQuote) errors += "bid-side depth below policy"
        if (askDepth < policy.minimumAskDepthQuote) errors += "ask-side depth below policy"
        return MarketQualityDecision(errors.isEmpty(), spreadBps, bidDepth, askDepth, errors)
    }

    private fun depth(
        levels: List<OrderBookLevel>,
        best: BigDecimal,
        count: Int,
        bandBps: BigDecimal,
        bidSide: Boolean
    ): BigDecimal {
        val factor = bandBps.divide(BigDecimal("10000"), 18, RoundingMode.HALF_EVEN)
        val limit = if (bidSide) best.multiply(BigDecimal.ONE.subtract(factor))
            else best.multiply(BigDecimal.ONE.add(factor))
        return levels.take(count).fold(BigDecimal.ZERO) { total, level ->
            val price = BigDecimal.valueOf(level.price)
            val withinBand = if (bidSide) price >= limit else price <= limit
            if (!withinBand) total else total.add(price.multiply(BigDecimal.valueOf(level.quantity)))
        }
    }
}
