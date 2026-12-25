package com.aitradx.risk
import kotlin.test.Test
import kotlin.test.assertFailsWith
class RiskSnapshotTest { @Test fun rejectsNegativeOpenRisk(){ assertFailsWith<IllegalArgumentException>{RiskSnapshot(100.0,-1.0,0.0,1)} } }
