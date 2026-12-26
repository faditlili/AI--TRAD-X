package com.aitradx.trading

import java.math.BigDecimal
import java.math.RoundingMode

data class AdaptiveExitConfig(
    val stopAtrMultiple: BigDecimal = BigDecimal("1.8"),
    val trailingAtrMultiple: BigDecimal = BigDecimal("2.5"),
    val breakEvenAtR: BigDecimal = BigDecimal("1.25"),
    val targetRMultiples: List<BigDecimal> = listOf(
        BigDecimal("1.5"), BigDecimal("2.5"), BigDecimal("4.0")
    ),
    val targetClosePercents: List<BigDecimal> = listOf(
        BigDecimal("30"), BigDecimal("30"), BigDecimal("20")
    )
) {
    init {
        require(stopAtrMultiple > BigDecimal.ZERO && trailingAtrMultiple > BigDecimal.ZERO)
        require(breakEvenAtR > BigDecimal.ZERO)
        require(targetRMultiples.isNotEmpty() && targetRMultiples.size == targetClosePercents.size)
        require(targetRMultiples.all { it > BigDecimal.ZERO })
        require(targetRMultiples.zipWithNext().all { (a, b) -> a < b })
        require(targetClosePercents.all { it > BigDecimal.ZERO && it <= BigDecimal("100") })
        require(targetClosePercents.fold(BigDecimal.ZERO) { total, value -> total.add(value) } <= BigDecimal("100"))
    }
}

/**
 * Builds a volatility/structure-aware staged exit plan.
 * The stop distance is the wider of ATR protection and the supplied structural swing.
 * Tick rounding is conservative and the returned stop is the price used for sizing.
 */
object AdaptiveExitPlanFactory {
    fun create(
        position: ExactPosition,
        atr: BigDecimal,
        structuralSwing: BigDecimal?,
        priceTick: BigDecimal,
        quantityStep: BigDecimal,
        config: AdaptiveExitConfig = AdaptiveExitConfig(),
        feeRatePerSide: BigDecimal = BigDecimal.ZERO,
        slippageBpsPerSide: BigDecimal = BigDecimal.ZERO
    ): TradeProtectionPlan? {
        if (atr <= BigDecimal.ZERO || priceTick <= BigDecimal.ZERO || quantityStep <= BigDecimal.ZERO) return null
        if (feeRatePerSide < BigDecimal.ZERO || slippageBpsPerSide < BigDecimal.ZERO) return null
        val slippageRate = slippageBpsPerSide.divide(BigDecimal("10000"), 34, RoundingMode.UP)
        val roundTripSideCost = feeRatePerSide.add(slippageRate)
        if (roundTripSideCost >= BigDecimal.ONE) return null
        if (structuralSwing != null && structuralSwing <= BigDecimal.ZERO) return null
        val long = position.side == PositionSide.LONG
        val atrDistance = atr.multiply(config.stopAtrMultiple)
        val structuralDistance = when {
            structuralSwing == null -> BigDecimal.ZERO
            long && structuralSwing < position.entryPrice -> position.entryPrice.subtract(structuralSwing)
            !long && structuralSwing > position.entryPrice -> structuralSwing.subtract(position.entryPrice)
            else -> BigDecimal.ZERO
        }
        val distance = maxOf(atrDistance, structuralDistance)
        if (distance <= BigDecimal.ZERO) return null

        val rawStop = if (long) position.entryPrice.subtract(distance) else position.entryPrice.add(distance)
        if (rawStop <= BigDecimal.ZERO) return null
        // Round the protective stop toward entry: never enlarge the modeled loss
        // merely because the exchange tick size is coarse.
        val stop = snap(rawStop, priceTick, if (long) RoundingMode.CEILING else RoundingMode.FLOOR)
        if (if (long) stop >= position.entryPrice else stop <= position.entryPrice) return null
        val actualRisk = position.entryPrice.subtract(stop).abs()
        if (actualRisk <= BigDecimal.ZERO) return null

        val targets = config.targetRMultiples.zip(config.targetClosePercents).map { (r, percent) ->
            val raw = if (long) position.entryPrice.add(actualRisk.multiply(r))
                else position.entryPrice.subtract(actualRisk.multiply(r))
            if (raw <= BigDecimal.ZERO) return null
            // Round profit targets away from entry so the configured R multiple
            // is not silently reduced by tick quantization.
            val rounded = snap(raw, priceTick, if (long) RoundingMode.CEILING else RoundingMode.FLOOR)
            ProfitTarget(rounded, percent)
        }
        val breakEvenRaw = if (long) {
            position.entryPrice.multiply(BigDecimal.ONE.add(roundTripSideCost))
                .divide(BigDecimal.ONE.subtract(roundTripSideCost), 34, RoundingMode.UP)
        } else {
            position.entryPrice.multiply(BigDecimal.ONE.subtract(roundTripSideCost))
                .divide(BigDecimal.ONE.add(roundTripSideCost), 34, RoundingMode.DOWN)
        }
        val breakEvenStop = snap(breakEvenRaw, priceTick, if (long) RoundingMode.CEILING else RoundingMode.FLOOR)
        return runCatching {
            TradeProtectionPlan(
                position = position,
                initialStop = stop,
                targets = targets,
                breakEvenAtR = config.breakEvenAtR,
                trailingAtrMultiple = config.trailingAtrMultiple,
                quantityStep = quantityStep,
                breakEvenStopPrice = breakEvenStop
            )
        }.getOrNull()
    }

    private fun snap(value: BigDecimal, tick: BigDecimal, mode: RoundingMode): BigDecimal =
        value.divide(tick, 0, mode).multiply(tick)
}
