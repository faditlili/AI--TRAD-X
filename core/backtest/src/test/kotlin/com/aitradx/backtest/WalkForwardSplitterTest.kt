package com.aitradx.backtest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WalkForwardSplitterTest {
    @Test fun createsExpandingTrainingWindowsWithEmbargo() {
        val folds = WalkForwardSplitter.split(30, WalkForwardConfig(10, 4, 4, 2))
        assertEquals(4, folds.size)
        assertEquals(10, folds[0].trainEndExclusive)
        assertEquals(12, folds[0].testStartInclusive)
        assertEquals(16, folds[0].testEndExclusive)
        assertEquals(14, folds[1].trainEndExclusive)
        assertTrue(folds.all { it.trainEndExclusive <= it.testStartInclusive && it.testSize == 4 })
    }

    @Test fun rejectsOverlappingTestWindows() {
        assertFailsWith<IllegalArgumentException> {
            WalkForwardSplitter.split(40, WalkForwardConfig(10, 8, 4))
        }
    }

    @Test fun rejectsDatasetWithoutCompleteFold() {
        assertFailsWith<IllegalArgumentException> {
            WalkForwardSplitter.split(10, WalkForwardConfig(8, 3, 1))
        }
    }
}
