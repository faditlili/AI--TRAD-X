package com.aitradx.market

/**
 * A breadth snapshot is publishable only when enough instruments have a valid,
 * finite movement value. Missing or non-finite values never count as unchanged.
 */
data class MarketBreadthSnapshot(
    val validMoveCount: Int,
    val advancingCount: Int,
    val decliningCount: Int,
    val unchangedCount: Int,
    val breadthPercent: Double?,
    val minimumCoverage: Int
) {
    val hasSufficientCoverage: Boolean
        get() = validMoveCount >= minimumCoverage

    val label: String
        get() = if (!hasSufficientCoverage) {
            "Insufficient coverage · $validMoveCount/$minimumCoverage markets"
        } else {
            "$advancingCount advancing · $decliningCount declining · 1m"
        }
}

object MarketBreadthCalculator {
    fun calculate(
        changesPercent: List<Double?>,
        minimumCoverage: Int
    ): MarketBreadthSnapshot {
        require(minimumCoverage > 0) { "minimumCoverage must be positive" }
        val valid = changesPercent.filterNotNull().filter(Double::isFinite)
        val advancing = valid.count { it > 0.0 }
        val declining = valid.count { it < 0.0 }
        val unchanged = valid.size - advancing - declining
        return MarketBreadthSnapshot(
            validMoveCount = valid.size,
            advancingCount = advancing,
            decliningCount = declining,
            unchangedCount = unchanged,
            breadthPercent = valid.size.takeIf { it >= minimumCoverage }?.let {
                advancing.toDouble() / it.toDouble() * 100.0
            },
            minimumCoverage = minimumCoverage
        )
    }
}
