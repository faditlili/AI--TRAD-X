package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertEquals
class ProviderCostEstimatorTest { @Test fun estimatesInputAndOutputCost(){ assertEquals(300L,ProviderCostEstimator.estimate(1000,1000,TokenPricing(100,200))) } }
