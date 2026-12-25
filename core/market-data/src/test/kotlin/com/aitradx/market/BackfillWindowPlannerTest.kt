package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
class BackfillWindowPlannerTest {
 @Test fun splitsLargeBackfillIntoBoundedWindows(){ val r=BackfillWindowPlanner.split(0,300_000,CandleInterval.M1,2); assertEquals(3,r.size); assertEquals(120_000L,r.first().last+1) }
}
