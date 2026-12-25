package com.aitradx.backtest

/** Expanding-window walk-forward plan. Ranges are half-open indices into chronological data. */
data class WalkForwardConfig(
    val initialTrainingBars: Int,
    val testBars: Int,
    val stepBars: Int,
    val embargoBars: Int = 0
) {
    init {
        require(initialTrainingBars >= 2)
        require(testBars >= 1)
        require(stepBars >= testBars) { "stepBars must be at least testBars to keep test folds disjoint" }
        require(embargoBars >= 0)
    }
}

data class WalkForwardFold(
    val index: Int,
    val trainStartInclusive: Int,
    val trainEndExclusive: Int,
    val testStartInclusive: Int,
    val testEndExclusive: Int
) {
    val trainingSize: Int get() = trainEndExclusive - trainStartInclusive
    val testSize: Int get() = testEndExclusive - testStartInclusive
}

object WalkForwardSplitter {
    fun split(totalBars: Int, config: WalkForwardConfig): List<WalkForwardFold> {
        require(totalBars > 0)
        val folds = mutableListOf<WalkForwardFold>()
        var trainEnd = config.initialTrainingBars
        var index = 0
        while (true) {
            val testStart = trainEnd + config.embargoBars
            val testEnd = testStart + config.testBars
            if (testEnd > totalBars) break
            folds += WalkForwardFold(index, 0, trainEnd, testStart, testEnd)
            index++
            trainEnd += config.stepBars
        }
        require(folds.isNotEmpty()) { "dataset is too short for one complete walk-forward fold" }
        return folds
    }
}
