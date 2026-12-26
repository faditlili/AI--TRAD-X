package com.aitradx.quant

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CrossAssetRiskAnalyticsTest {
    @Test fun alignsReturnsByFullIntervalAndFindsPerfectCorrelationAndBeta() {
        val benchmark = (0..30).map { i -> PriceObservation(i.toLong(), 100.0 + i * 2.0) }
        val asset = (0..30).map { i -> PriceObservation(i.toLong(), 50.0 + i.toDouble()) }
        val result = CrossAssetRiskAnalytics.calculate(mapOf("BTC" to benchmark, "ETH" to asset), "BTC", 1L, 365.0, 20)
        assertEquals(1.0, result.correlationMatrix.getValue("BTC").getValue("ETH")!!, 1e-8)
        assertEquals(1.0, result.correlationMatrix.getValue("ETH").getValue("BTC")!!, 1e-8)
        assertEquals(1.0, result.betaToBenchmark.getValue("ETH")!!, 1e-8)
        assertEquals(30, result.observationsBySymbol.getValue("ETH"))
    }

    @Test fun excludesGapsAndDoesNotMatchDifferentReturnIntervals() {
        val benchmark = (0..4).map { i -> PriceObservation(i.toLong(), 100.0 + i * 3.0) }
        val asset = listOf(PriceObservation(0, 50.0), PriceObservation(2, 52.0), PriceObservation(3, 54.0), PriceObservation(4, 55.0))
        val result = CrossAssetRiskAnalytics.calculate(mapOf("BTC" to benchmark, "ETH" to asset), "BTC", 1L, 365.0, 3)
        assertEquals(2, result.observationsBySymbol.getValue("ETH"))
        assertNull(result.correlationMatrix.getValue("ETH").getValue("BTC"))
        assertNull(result.betaToBenchmark["ETH"])
        assertNull(result.annualizedVolatility["ETH"])
    }

    @Test fun reportsInsufficientHistoryInsteadOfInventingMetrics() {
        val history = (0..5).map { PriceObservation(it.toLong(), 100.0 + it) }
        val result = CrossAssetRiskAnalytics.calculate(mapOf("BTC" to history), "BTC", 1L, 365.0, 20)
        assertNull(result.betaToBenchmark["BTC"])
        assertNull(result.annualizedVolatility["BTC"])
        assertNull(result.correlationMatrix.getValue("BTC")["BTC"])
    }

    @Test fun rejectsDuplicateOrUnorderedTimestamps() {
        assertFailsWith<IllegalArgumentException> {
            CrossAssetRiskAnalytics.calculate(mapOf("BTC" to listOf(PriceObservation(1, 100.0), PriceObservation(1, 101.0))), "BTC", 1L, 365.0)
        }
    }

    @Test fun rejectsMissingBenchmark() {
        assertFailsWith<IllegalArgumentException> {
            CrossAssetRiskAnalytics.calculate(mapOf("ETH" to listOf(PriceObservation(1, 1.0), PriceObservation(2, 2.0))), "BTC", 1L, 365.0)
        }
    }
}
