package com.aitradx.backtest
import kotlin.test.Test
import kotlin.test.assertEquals
class WalkForwardSplitTest { @Test fun createsChronologicalWindows(){ val w=WalkForwardSplit.create(100,50,10,10); assertEquals(5,w.size); assertEquals(50,w.first().trainingEndExclusive) } }
