package com.aitradx.model

import com.aitradx.device.DeviceSnapshot
import com.aitradx.device.NetworkTransport
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ModelRuntimeDevicePolicyTest {
    private class Backend : ModelBackend {
        override val format = ModelFormat.GGUF
        var calls = 0
        var budget: Long? = null
        override fun load(artifact: ModelArtifact, memoryBudgetBytes: Long) {
            calls++
            budget = memoryBudgetBytes
        }
        override fun generate(prompt: String, maxTokens: Int) = "ok"
        override fun unload() = Unit
    }

    private fun snapshot(
        memory: Long? = 4L * 1024 * 1024 * 1024,
        thermal: Int? = 0,
        battery: Int? = 90,
        charging: Boolean? = false
    ) = DeviceSnapshot(
        capturedAt = 1L,
        availableMemoryBytes = memory,
        totalMemoryBytes = 8L * 1024 * 1024 * 1024,
        thermalStatus = thermal,
        batteryPercent = battery,
        isCharging = charging,
        networkTransport = emptySet<NetworkTransport>(),
        validatedInternet = false
    )

    @Test fun usesConservativeDeviceBudgetWithoutSubtractingReserveTwice() {
        withArtifact { artifact, cache ->
            val backend = Backend()
            val runtime = ModelRuntime(
                mapOf(ModelFormat.GGUF to backend),
                VerifiedFileArtifactStager(cache),
                ModelMemoryArbiter(512L * 1024 * 1024)
            )
            val estimate = ModelMemoryEstimate(100, 1, 1, 1, 1, 1)
            runtime.load(artifact, estimate, snapshot(), powerSaveMode = false)
            assertEquals((4L * 1024 * 1024 * 1024 * 0.35).toLong(), backend.budget)
        }
    }

    @Test fun rejectsMissingMemoryOrThermalTelemetryBeforeBackendLoad() {
        withArtifact { artifact, cache ->
            val backend = Backend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            val estimate = ModelMemoryEstimate(100, 1, 1, 1, 1, 1)
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(memory = null), false)
            }
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(thermal = null), false)
            }
            assertEquals(0, backend.calls)
        }
    }

    @Test fun blocksHotDeviceBatterySaverAndLowBattery() {
        withArtifact { artifact, cache ->
            val backend = Backend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            val estimate = ModelMemoryEstimate(100, 1, 1, 1, 1, 1)
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(thermal = 4), false)
            }
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(), true)
            }
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(battery = 10), false)
            }
            assertEquals(0, backend.calls)
        }
    }

    @Test fun countsGpuReservationInAllowedThermalState() {
        withArtifact { artifact, cache ->
            val backend = Backend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            val budget = (4L * 1024 * 1024 * 1024 * 0.35).toLong()
            val estimate = ModelMemoryEstimate(
                residentWeightsBytes = budget - 500,
                layerCount = 1,
                keyValueHeadCount = 1,
                headDimension = 1,
                contextTokens = 1,
                bytesPerKeyValueElement = 1,
                gpuReservationBytes = 1_000
            )
            assertFailsWith<IllegalArgumentException> {
                runtime.load(artifact, estimate, snapshot(thermal = 2), false)
            }
            assertEquals(0, backend.calls)
        }
    }

    private fun withArtifact(block: (ModelArtifact, File) -> Unit) {
        val file = File.createTempFile("aitradx-policy", ".gguf")
        val cache = Files.createTempDirectory("aitradx-policy-cache").toFile()
        try {
            file.writeBytes(ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                .put("GGUF".toByteArray(Charsets.US_ASCII)).putInt(3).putLong(1).putLong(1).array())
            val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
            block(ModelArtifact("policy-model", "Policy model", ModelFormat.GGUF, file.absolutePath, file.length(), digest), cache)
        } finally {
            file.delete()
            cache.deleteRecursively()
        }
    }
}
