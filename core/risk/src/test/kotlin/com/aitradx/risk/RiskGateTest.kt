package com.aitradx.risk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class RiskGateTest {
 @Test fun disabledByDefault(){ assertFalse(RiskGate(RiskPolicy()).evaluate(RiskRequest(1000.0,5.0,0.0,0.0)).allowed) }
 @Test fun rejectsExcessiveRisk(){
  val gate=RiskGate(RiskPolicy(enabled=true,maxRiskPerTradePct=1.0))
  assertFalse(gate.evaluate(RiskRequest(1000.0,20.0,0.0,0.0)).allowed)
 }
 @Test fun acceptsWithinLimits(){
  val gate=RiskGate(RiskPolicy(enabled=true))
  assertTrue(gate.evaluate(RiskRequest(1000.0,5.0,0.0,0.0)).allowed)
 }
 @Test fun acceptsExactRiskBoundaryAndRejectsAboveIt(){
  val gate=RiskGate(RiskPolicy(enabled=true,maxRiskPerTradePct=1.0))
  assertTrue(gate.evaluate(RiskRequest(1000.0,10.0,0.0,0.0)).allowed)
  assertFalse(gate.evaluate(RiskRequest(1000.0,10.000000000000002,0.0,0.0)).allowed)
 }

}
