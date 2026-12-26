package com.aitradx.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelMemoryArbiterTest {
    private fun estimate(
        weights: Long = 100,
        context: Long = 128,
        gpu: Long = 0,
        workspace: Long = 0,
        margin: Long = 0
    ) = ModelMemoryEstimate(
        residentWeightsBytes = weights,
        layerCount = 2,
        keyValueHeadCount = 2,
        headDimension = 8,
        contextTokens = context,
        bytesPerKeyValueElement = 2,
        workspaceBytes = workspace,
        gpuReservationBytes = gpu,
        safetyMarginBytes = margin
    )

    @Test fun computesBothKeyAndValueCacheAndScalesWithContext() {
        val short = estimate(context = 128).requiredBytes(false)!!
        val long = estimate(context = 256).requiredBytes(false)!!
        assertEquals(2L, (long - 100L) / (short - 100L))
    }

    @Test fun includesWorkspaceMarginAndGpuReservationOnlyWhenGpuAllowed() {
        val cpu = estimate(gpu = 50, workspace = 20, margin = 10).requiredBytes(false)!!
        val gpu = estimate(gpu = 50, workspace = 20, margin = 10).requiredBytes(true)!!
        assertEquals(50L, gpu - cpu)
    }

    @Test fun rejectsUnknownEstimateClosed() {
        val result = ModelMemoryArbiter(0).decide(10_000, null, false)
        assertFalse(result.allowed)
        assertEquals("model memory estimate unavailable", result.reason)
    }

    @Test fun rejectsWhenReserveCannotBeMet() {
        assertFalse(ModelMemoryArbiter(512).decide(256, estimate(), true).allowed)
    }

    @Test fun allowsOnlyWhenFullEstimateFitsAfterReserve() {
        val required = estimate().requiredBytes(false)!!
        assertTrue(ModelMemoryArbiter(100).decide(required + 100, estimate(), false).allowed)
        assertFalse(ModelMemoryArbiter(100).decide(required + 99, estimate(), false).allowed)
    }

    @Test fun rejectsArithmeticOverflowInsteadOfUnderestimating() {
        val huge = ModelMemoryEstimate(1, Long.MAX_VALUE, 2, 2, 2, 2)
        assertNull(huge.requiredBytes(false))
        assertFalse(ModelMemoryArbiter(0).decide(Long.MAX_VALUE, huge, false).allowed)
    }

    @Test fun rejectsInvalidMemoryObservation() {
        assertFalse(ModelMemoryArbiter(0).decide(-1, estimate(), false).allowed)
    }
}
