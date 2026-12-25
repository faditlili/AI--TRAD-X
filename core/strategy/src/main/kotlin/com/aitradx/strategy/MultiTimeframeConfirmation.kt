package com.aitradx.strategy

import com.aitradx.market.CandleInterval
import com.aitradx.market.CandleValidator
import java.math.BigDecimal
import java.math.RoundingMode

data class TimeframeRequirement(
    val id: String,
    val weight: BigDecimal,
    val maximumDataAgeMillis: Long,
    val required: Boolean = true,
    /** Relative timeframe rank; larger values represent slower, higher timeframes. */
    val rank: Int = 0
) {
    init {
        require(id.isNotBlank())
        require(weight > BigDecimal.ZERO)
        require(maximumDataAgeMillis > 0)
        require(rank >= 0)
    }
}

data class TimeframeInput(val requirement: TimeframeRequirement, val context: StrategyContext)

data class TimeframeEvidence(
    val timeframe: String,
    val direction: Direction,
    val score: BigDecimal,
    val accepted: Boolean,
    val reasons: List<String>
)

data class MultiTimeframeDecision(
    val symbol: String,
    val direction: Direction,
    /** Weighted directional agreement from 0 to 1, not a win probability. */
    val agreement: BigDecimal,
    val evidence: List<TimeframeEvidence>,
    val reasons: List<String>
)

data class MultiTimeframePolicy(
    val minimumAgreement: BigDecimal = BigDecimal("0.70"),
    val minimumActiveTimeframes: Int = 2,
    val requireHigherTimeframeAgreement: Boolean = true
) {
    init {
        require(minimumAgreement > BigDecimal.ZERO && minimumAgreement <= BigDecimal.ONE)
        require(minimumActiveTimeframes >= 1)
    }
}

/**
 * Fail-closed multi-timeframe confluence. Each timeframe is evaluated separately
 * and stale, mismatched-symbol, malformed, or mixed-interval inputs cannot vote.
 */
class MultiTimeframeConfirmation(
    private val strategy: Strategy,
    private val policy: MultiTimeframePolicy = MultiTimeframePolicy()
) {
    fun evaluate(
        symbol: String,
        inputs: List<TimeframeInput>,
        nowMillis: Long
    ): MultiTimeframeDecision {
        require(symbol.isNotBlank() && nowMillis >= 0)
        require(inputs.map { it.requirement.id }.distinct().size == inputs.size) { "timeframe ids must be unique" }
        val evidence = inputs.map { input ->
            val req = input.requirement
            val ctx = input.context
            val rawClosed = ctx.candles.filter { it.isClosed }
            val monotonic = rawClosed.zipWithNext().all { (a, b) -> b.closeTime > a.closeTime }
            val closed = rawClosed.sortedBy { it.closeTime }
            val latest = closed.lastOrNull()
            val invalidCandle = closed.firstOrNull {
                it.symbol != symbol || CandleValidator.validate(it).isNotEmpty()
            }
            val mixedIntervals = closed.map { it.interval }.distinct().size > 1
            val expectedInterval = CandleInterval.fromWire(req.id)
            val invalid = when {
                expectedInterval == null -> "unsupported timeframe id"
                ctx.symbol != symbol -> "symbol mismatch"
                ctx.nowMillis > nowMillis || ctx.nowMillis < 0 -> "invalid context clock"
                latest == null -> "no closed candle"
                latest.closeTime > nowMillis -> "future candle"
                nowMillis - latest.closeTime > req.maximumDataAgeMillis -> "stale timeframe data"
                !monotonic -> "non-monotonic candles"
                invalidCandle != null -> "invalid or mismatched candle in timeframe history"
                mixedIntervals -> "mixed candle intervals in timeframe history"
                closed.any { it.interval != req.id } -> "candle interval does not match timeframe requirement"
                closed.any { it.closeTime - it.openTime + 1L != expectedInterval.durationMillis } ->
                    "candle duration does not match timeframe requirement"
                else -> null
            }
            if (invalid != null) {
                TimeframeEvidence(req.id, Direction.NEUTRAL, BigDecimal.ZERO, false, listOf(invalid))
            } else {
                val result = runCatching { strategy.evaluate(ctx.copy(candles = closed)) }.getOrNull()
                if (result == null || result.symbol != symbol ||
                    !result.confidence.isFinite() || result.confidence !in 0.0..1.0
                ) {
                    TimeframeEvidence(req.id, Direction.NEUTRAL, BigDecimal.ZERO, false, listOf("strategy evaluation invalid"))
                } else {
                    TimeframeEvidence(
                        req.id, result.direction,
                        BigDecimal.valueOf(result.confidence), true, result.reasons
                    )
                }
            }
        }
        val byId = inputs.map { it.requirement }.associateBy { it.id }
        val requiredFailures = evidence.filter { !it.accepted && byId[it.timeframe]?.required == true }
        val active = evidence.filter { it.accepted && it.direction != Direction.NEUTRAL }
        val longWeight = active.filter { it.direction == Direction.LONG_BIAS }
            .fold(BigDecimal.ZERO) { acc, item -> acc.add(byId.getValue(item.timeframe).weight.multiply(item.score)) }
        val shortWeight = active.filter { it.direction == Direction.SHORT_BIAS }
            .fold(BigDecimal.ZERO) { acc, item -> acc.add(byId.getValue(item.timeframe).weight.multiply(item.score)) }
        val totalWeight = evidence.filter { it.accepted }
            .fold(BigDecimal.ZERO) { acc, item -> acc.add(byId.getValue(item.timeframe).weight) }
        val winner = if (longWeight > shortWeight) Direction.LONG_BIAS
            else if (shortWeight > longWeight) Direction.SHORT_BIAS else Direction.NEUTRAL
        val winningWeight = maxOf(longWeight, shortWeight)
        val agreement = if (totalWeight.signum() == 0) BigDecimal.ZERO
            else winningWeight.divide(totalWeight, 8, RoundingMode.HALF_EVEN)
        val higherConflict = if (policy.requireHigherTimeframeAgreement && winner != Direction.NEUTRAL) {
            val ordered = inputs.sortedByDescending { it.requirement.rank }
            val highest = ordered.firstOrNull()?.requirement?.id
            evidence.firstOrNull { it.timeframe == highest && it.accepted }?.let {
                it.direction != Direction.NEUTRAL && it.direction != winner
            } ?: false
        } else false

        val reasons = buildList {
            if (requiredFailures.isNotEmpty()) add("required timeframe unavailable: " + requiredFailures.joinToString { it.timeframe })
            if (active.size < policy.minimumActiveTimeframes) add("insufficient active timeframe confirmations")
            if (winner == Direction.NEUTRAL) add("no directional weight advantage")
            if (agreement < policy.minimumAgreement) add("weighted agreement below threshold")
            if (higherConflict) add("higher timeframe conflicts with proposed direction")
        }
        val accepted = reasons.isEmpty()
        return MultiTimeframeDecision(
            symbol,
            if (accepted) winner else Direction.NEUTRAL,
            agreement,
            evidence,
            reasons.ifEmpty { listOf("multi-timeframe confirmation passed") }
        )
    }
}
