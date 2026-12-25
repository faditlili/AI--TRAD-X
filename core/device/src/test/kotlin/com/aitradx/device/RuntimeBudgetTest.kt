package com.aitradx.device
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class RuntimeBudgetTest {
 @Test fun hotDeviceReducesBudgetAndDisablesGpu() {
  val budget=RuntimeBudget.conservative(2_000_000_000L,4)
  assertTrue(budget.maxModelMemoryBytes<=350_000_000L)
  assertFalse(budget.allowGpu)
  assertTrue(budget.pauseBackgroundInference)
 }
 @Test fun coolDeviceUsesConservativeMemoryFraction() {
  val budget=RuntimeBudget.conservative(1_000_000_000L,1)
  assertEquals(350_000_000L,budget.maxModelMemoryBytes)
  assertTrue(budget.allowGpu)
 }
}
