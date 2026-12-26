package com.aitradx.quant

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrossAssetRiskAnalyticsTest {
    @Test fun alignsReturnsByTimestampAndFindsPerfectCorrelationAndBeta() {
        val benchmark = (0..30).map { i -> PriceObservation(i.toLong(), 100.0 + i * 2.0) }
        val asset = (0..30).map { i -> PriceObservation(i.toLong(), 50.0 + i.toDouble()) }
        val result = CrossAssetRiskAnalytics.calculate(
            mapOf("BTC" to benchmark, "ETH" to asset), "BTC", 365.0, 20
        )
        assertEquals(1.0, result.correlationMatrix.getValue("BTC").getValue("ETH")!!, 1e-8)
        assertEquals(1.0, result.correlationMatrix.getValue("ETH").getValue("BTC")!!, 1e-8)
        assertEquals(1.0, result.betaToBenchmark.getValue("ETH")!!, 1e-8)
        assertEquals(30, result.observationsBySymbol.getValue("ETH"))
    }

    @Test fun reportsInsufficientHistoryInsteadOfInventingMetrics() {
        val history = (0..5).map { PriceObservation(it.toLong(), 100.0 + it) }
        val result = CrossAssetRiskAnalytics.calculate(mapOf("BTC" to history), "BTC", 365.0, 20)
        assertNull(result.betaToBenchmark["BTC"])
        assertNull(result.annualizedVolatility["BTC"])
        assertNull(result.correlationMatrix.getValue("BTC")["BTC"])
    }

    @Test fun rejectsDuplicateOrUnorderedTimestamps() {
        assertFailsWith<IllegalArgumentException> {
            CrossAssetRiskAnalytics.calculate(
                mapOf("BTC" to listOf(PriceObservation(1, 100.0), PriceObservation(1, 101.0))),
                "BTC", 365.0
            )
        }
    }

    @Test fun rejectsMissingBenchmark() {
        assertFailsWith<IllegalArgumentException> {
            CrossAssetRiskAnalytics.calculate(
                mapOf("ETH" to listOf(PriceObservation(1, 1.0), PriceObservation(2, 2.0))),
                "BTC", 365.0
            )
        }
    }
}
