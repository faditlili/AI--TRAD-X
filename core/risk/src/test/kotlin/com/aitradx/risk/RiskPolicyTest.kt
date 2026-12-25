package com.aitradx.risk
import kotlin.test.Test
import kotlin.test.assertFailsWith
class RiskPolicyTest {
 @Test fun rejectsNanLimit(){ assertFailsWith<IllegalArgumentException> { RiskPolicy(enabled=true,maxRiskPerTradePct=Double.NaN) } }
 @Test fun rejectsLimitAboveOneHundred(){ assertFailsWith<IllegalArgumentException> { RiskPolicy(enabled=true,maxDailyLossPct=101.0) } }
}
