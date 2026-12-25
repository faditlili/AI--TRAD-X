package com.aitradx.market

import java.math.BigDecimal
import java.math.RoundingMode

enum class ExchangeOrderSide { BUY, SELL }
enum class ExchangeOrderType { LIMIT, MARKET }

data class PriceRule(
    val minPrice: BigDecimal,
    val maxPrice: BigDecimal,
    val tickSize: BigDecimal
) {
    init { require(minPrice >= BigDecimal.ZERO && maxPrice >= BigDecimal.ZERO && tickSize >= BigDecimal.ZERO) }
}

data class QuantityRule(
    val minQuantity: BigDecimal,
    val maxQuantity: BigDecimal,
    val stepSize: BigDecimal
) {
    init { require(minQuantity >= BigDecimal.ZERO && maxQuantity >= BigDecimal.ZERO && stepSize >= BigDecimal.ZERO) }
}

data class NotionalRule(
    val minNotional: BigDecimal?,
    val maxNotional: BigDecimal?,
    val applyMinToMarket: Boolean,
    val applyMaxToMarket: Boolean
) {
    init {
        require(minNotional == null || minNotional >= BigDecimal.ZERO)
        require(maxNotional == null || maxNotional >= BigDecimal.ZERO)
        require(minNotional == null || maxNotional == null || minNotional <= maxNotional)
    }
}

data class PercentPriceRule(
    val multiplierDown: BigDecimal,
    val multiplierUp: BigDecimal
) {
    init { require(multiplierDown > BigDecimal.ZERO && multiplierUp >= multiplierDown) }
}

data class PercentPriceBySideRule(
    val bidMultiplierDown: BigDecimal,
    val bidMultiplierUp: BigDecimal,
    val askMultiplierDown: BigDecimal,
    val askMultiplierUp: BigDecimal
) {
    init {
        require(bidMultiplierDown > BigDecimal.ZERO && bidMultiplierUp >= bidMultiplierDown)
        require(askMultiplierDown > BigDecimal.ZERO && askMultiplierUp >= askMultiplierDown)
    }
}

data class SymbolTradingRules(
    val symbol: MarketSymbol,
    val status: String,
    val spotTradingAllowed: Boolean,
    val price: PriceRule?,
    val lotSize: QuantityRule?,
    val marketLotSize: QuantityRule?,
    val minNotional: NotionalRule?,
    val notional: NotionalRule?,
    val percentPrice: PercentPriceRule?,
    val percentPriceBySide: PercentPriceBySideRule?,
    /** Additional filters requiring account/order-context validation before live execution. */
    val unverifiedFilterTypes: Set<String> = emptySet()
) {
    val paperOrderRulesSupported: Boolean
        get() = status == "TRADING" && spotTradingAllowed && price != null && lotSize != null

    /**
     * Live validation is deliberately unavailable: public symbol filters do not
     * establish account permissions, balances, order-count limits or execution state.
     */
    @Deprecated("Live execution is not implemented; keep this capability disabled.")
    val liveOrderValidationComplete: Boolean
        get() = false
}

data class ExchangeInfoSnapshot(
    val serverTime: Long,
    val fetchedAt: Long,
    val symbols: Map<String, SymbolTradingRules>
) {
    init { require(serverTime >= 0 && fetchedAt >= 0 && symbols.isNotEmpty()) }
    fun isFresh(nowMillis: Long, maxAgeMillis: Long): Boolean =
        nowMillis >= fetchedAt && maxAgeMillis > 0 && nowMillis - fetchedAt <= maxAgeMillis
}

data class OrderRuleRequest(
    val side: ExchangeOrderSide,
    val type: ExchangeOrderType,
    val quantity: BigDecimal,
    val price: BigDecimal? = null,
    /** Required for market-order notional checks and percent-price checks. */
    val referencePrice: BigDecimal? = null
)

data class OrderRuleResult(val accepted: Boolean, val violations: List<String>)

object ExchangeOrderValidator {
    fun validate(rules: SymbolTradingRules, request: OrderRuleRequest): OrderRuleResult {
        val errors = mutableListOf<String>()
        val q = request.quantity
        if (!rules.paperOrderRulesSupported) errors += "symbol rules are incomplete or symbol is not tradable"
        if (q <= BigDecimal.ZERO) errors += "quantity must be positive"
        rules.lotSize?.let { validateQuantity("LOT_SIZE", it, q, errors) }
        if (request.type == ExchangeOrderType.MARKET) {
            rules.marketLotSize?.let { validateQuantity("MARKET_LOT_SIZE", it, q, errors) }
        }
        val price = request.price
        if (price != null) {
            if (price <= BigDecimal.ZERO) errors += "price must be positive"
            rules.price?.let { validatePrice(it, price, errors) }
            val reference = request.referencePrice
            if (reference == null || reference <= BigDecimal.ZERO) {
                if (rules.percentPrice != null || rules.percentPriceBySide != null) {
                    errors += "reference price required for percent-price filters"
                }
            } else {
                rules.percentPrice?.let {
                    val lower = reference.multiply(it.multiplierDown)
                    val upper = reference.multiply(it.multiplierUp)
                    if (price < lower || price > upper) errors += "PERCENT_PRICE violation"
                }
                rules.percentPriceBySide?.let {
                    val down = if (request.side == ExchangeOrderSide.BUY) it.bidMultiplierDown else it.askMultiplierDown
                    val up = if (request.side == ExchangeOrderSide.BUY) it.bidMultiplierUp else it.askMultiplierUp
                    if (price < reference.multiply(down) || price > reference.multiply(up)) {
                        errors += "PERCENT_PRICE_BY_SIDE violation"
                    }
                }
            }
        } else if (request.type == ExchangeOrderType.LIMIT) {
            errors += "limit order requires a price"
        }

        val notionalPrice = price ?: request.referencePrice
        if (notionalPrice == null || notionalPrice <= BigDecimal.ZERO) {
            if (request.type == ExchangeOrderType.MARKET &&
                (rules.minNotional?.applyMinToMarket == true || rules.notional?.let { it.applyMinToMarket || it.applyMaxToMarket } == true)
            ) errors += "reference price required for market notional validation"
        } else {
            val notionalValue = notionalPrice.multiply(q)
            rules.minNotional?.let {
                if (request.type != ExchangeOrderType.MARKET || it.applyMinToMarket) {
                    val min = it.minNotional
                    if (min != null && notionalValue < min) errors += "MIN_NOTIONAL violation"
                }
            }
            rules.notional?.let {
                if (request.type != ExchangeOrderType.MARKET || it.applyMinToMarket) {
                    val min = it.minNotional
                    if (min != null && notionalValue < min) errors += "NOTIONAL minimum violation"
                }
                if (request.type != ExchangeOrderType.MARKET || it.applyMaxToMarket) {
                    val max = it.maxNotional
                    if (max != null && notionalValue > max) errors += "NOTIONAL maximum violation"
                }
            }
        }
        return OrderRuleResult(errors.isEmpty(), errors.distinct())
    }

    fun snapPrice(price: BigDecimal, tickSize: BigDecimal, roundingMode: RoundingMode): BigDecimal {
        require(price > BigDecimal.ZERO && tickSize > BigDecimal.ZERO)
        return price.divide(tickSize, 0, roundingMode).multiply(tickSize)
    }

    fun snapQuantityDown(quantity: BigDecimal, stepSize: BigDecimal): BigDecimal {
        require(quantity > BigDecimal.ZERO && stepSize > BigDecimal.ZERO)
        return quantity.divide(stepSize, 0, RoundingMode.DOWN).multiply(stepSize)
    }

    private fun validatePrice(rule: PriceRule, price: BigDecimal, errors: MutableList<String>) {
        if (rule.minPrice > BigDecimal.ZERO && price < rule.minPrice) errors += "PRICE_FILTER below minimum"
        if (rule.maxPrice > BigDecimal.ZERO && price > rule.maxPrice) errors += "PRICE_FILTER above maximum"
        if (rule.tickSize > BigDecimal.ZERO && price.remainder(rule.tickSize).compareTo(BigDecimal.ZERO) != 0) {
            errors += "PRICE_FILTER tick size mismatch"
        }
    }

    private fun validateQuantity(name: String, rule: QuantityRule, quantity: BigDecimal, errors: MutableList<String>) {
        if (rule.minQuantity > BigDecimal.ZERO && quantity < rule.minQuantity) errors += "$name below minimum"
        if (rule.maxQuantity > BigDecimal.ZERO && quantity > rule.maxQuantity) errors += "$name above maximum"
        if (rule.stepSize > BigDecimal.ZERO && quantity.remainder(rule.stepSize).compareTo(BigDecimal.ZERO) != 0) {
            errors += "$name step size mismatch"
        }
    }
}
