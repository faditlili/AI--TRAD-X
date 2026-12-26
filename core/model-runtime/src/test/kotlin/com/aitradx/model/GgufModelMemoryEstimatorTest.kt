package com.aitradx.model

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GgufModelMemoryEstimatorTest {
    @Test fun estimatesFromValidatedArchitectureMetadata() {
        val file = File.createTempFile("aitradx-memory", ".gguf")
        try {
            GgufTestFixture.write(file, metadataCount = 7L, memoryMetadata = true)
            val estimate = GgufModelMemoryEstimator.estimate(file)
            assertNotNull(estimate)
            assertEquals(file.length(), estimate.residentWeightsBytes)
            assertEquals(32L, estimate.layerCount)
            assertEquals(8L, estimate.keyValueHeadCount)
            assertEquals(128L, estimate.headDimension)
            assertEquals(2048L, estimate.contextTokens)
            assertNotNull(estimate.requiredBytes(allowGpu = false))
        } finally { file.delete() }
    }

    @Test fun rejectsMissingArchitectureMetadataRatherThanGuessing() {
        val file = File.createTempFile("aitradx-memory", ".gguf")
        try {
            GgufTestFixture.write(file)
            assertNull(GgufModelMemoryEstimator.estimate(file))
        } finally { file.delete() }
    }
}
