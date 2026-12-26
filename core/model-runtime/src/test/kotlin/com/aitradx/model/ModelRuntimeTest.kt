package com.aitradx.model

import java.io.File
import java.security.MessageDigest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeBackend : ModelBackend {
    override val format = ModelFormat.GGUF
    var loaded = false
    var failLoad = false
    var failGenerate = false
    var failUnload = false
    var failOnLoadCall: Int? = null
    var failOnLoadCalls: Set<Int> = emptySet()
    var failUnloadOnCall: Int? = null
    var loadCalls = 0
    var unloadCalls = 0
    var lastLoadedArtifact: ModelArtifact? = null
    var lastBudgetBytes: Long? = null
    override fun load(artifact: ModelArtifact, memoryBudgetBytes: Long) {
        loadCalls++
        lastLoadedArtifact = artifact
        lastBudgetBytes = memoryBudgetBytes
        loaded = true
        if (failLoad || loadCalls == failOnLoadCall || loadCalls in failOnLoadCalls) error("native initialization failed")
    }
    override fun generate(prompt: String, maxTokens: Int): String {
        if (failGenerate) error("native generation failed")
        return "ok"
    }
    override fun unload() {
        unloadCalls++
        if (failUnload || unloadCalls == failUnloadOnCall) error("native shutdown failed")
        loaded = false
    }
}

class ModelRuntimeTest {
    private fun estimate() = ModelMemoryEstimate(32, 1, 1, 1, 1, 2)
    private fun runtime(backend: FakeBackend, cache: File) =
        ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache), ModelMemoryArbiter(0))

    @Test fun rejectsContradictoryRuntimeTelemetryStates() {
        assertFailsWith<IllegalArgumentException> {
            ModelRuntimeState(null, 0L, false, null, ModelRuntimePhase.READY)
        }
        assertFailsWith<IllegalArgumentException> {
            ModelRuntimeState(null, 0L, true, null, ModelRuntimePhase.GENERATING)
        }
        assertFailsWith<IllegalArgumentException> {
            ModelRuntimeState(null, 0L, false, null, ModelRuntimePhase.FAILED)
        }
        assertFailsWith<IllegalArgumentException> {
            ModelRuntimeState(null, 1L, false, null, ModelRuntimePhase.IDLE)
        }
    }

    @Test fun loadsGeneratesAndUnloadsVerifiedStagedArtifact() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            runtime.load(artifact, estimate(), 1_000, false)
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertEquals(1_000L, runtime.state.value.allocatedBytes)
            assertEquals("ok", runtime.generate("hello", 10))
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertFalse(runtime.state.value.inferenceInProgress)
            assertTrue(File(backend.lastLoadedArtifact!!.localPath).canonicalPath.startsWith(cache.canonicalPath))
            assertEquals(1_000L, backend.lastBudgetBytes)
            runtime.unload()
            assertFalse(backend.loaded)
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            assertNull(runtime.state.value.activeModelId)
        }
    }

    @Test fun loadingTheSameReadyArtifactIsIdempotent() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            runtime.load(artifact, estimate(), 1_000, false)
            assertEquals(1, backend.loadCalls)
            assertEquals(0, backend.unloadCalls)
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
        }
    }

    @Test fun unloadsActiveModelAfterGenerationFailure() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply { failGenerate = true }
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            assertFailsWith<IllegalStateException> { runtime.generate("trigger failure", 8) }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertTrue(backend.loaded)

            runtime.unload()

            assertFalse(backend.loaded)
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            assertNull(runtime.state.value.activeModelId)
        }
    }

    @Test fun rejectedReplacementDoesNotMaskAnExistingRuntimeFault() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply { failGenerate = true }
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            assertFailsWith<IllegalStateException> { runtime.generate("trigger fault", 8) }
            val invalidReplacement = artifact.copy(id = "bad-replacement", sha256 = "b".repeat(64))
            assertFailsWith<IllegalArgumentException> {
                runtime.load(invalidReplacement, estimate(), 1_000, false)
            }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertFailsWith<IllegalStateException> { runtime.generate("must remain blocked", 8) }
            runtime.unload()
        }
    }

    @Test fun sourceMutationAfterStagingDoesNotChangeBackendInput() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val staged = stager.stage(artifact)
            File(artifact.localPath).writeText("tampered-after-stage")
            val backend = FakeBackend()
            runtime(backend, cache).load(artifact, estimate(), 1_000, false)
            assertEquals(staged.localPath, backend.lastLoadedArtifact!!.localPath)
        }
    }

    @Test fun reusesVerifiedCacheEvenWhenOriginalSourceIsGone() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val first = stager.stage(artifact)
            File(artifact.localPath).delete()
            val second = stager.stage(artifact)
            assertEquals(first.localPath, second.localPath)
            assertTrue(ModelArtifactVerifier.verify(File(second.localPath), artifact.sha256))
        }
    }

    @Test fun rejectsCorruptedExistingCacheEntry() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val staged = stager.stage(artifact)
            File(staged.localPath).setWritable(true, true)
            File(staged.localPath).writeText("corrupt")
            assertFailsWith<IllegalArgumentException> { stager.stage(artifact) }
        }
    }

    @Test fun rejectsModifiedArtifactBeforeBackendLoad() {
        withArtifact { artifact, cache ->
            File(artifact.localPath).writeText("tampered")
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, estimate(), 1_000, false) }
            assertEquals(0, backend.loadCalls)
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
        }
    }

    @Test fun failedReplacementVerificationKeepsPreviousModelReady() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            val invalidReplacement = artifact.copy(id = "replacement", sha256 = "b".repeat(64))
            assertFailsWith<IllegalArgumentException> {
                runtime.load(invalidReplacement, estimate(), 1_000, false)
            }
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertEquals("IllegalArgumentException", runtime.state.value.lastErrorCode)
            assertEquals("ok", runtime.generate("previous model remains usable", 4))
        }
    }

    @Test fun rejectsFormatsWithoutDedicatedVerifiedParsers() {
        val source = File.createTempFile("aitradx-unverified-model", ".bin")
        val cache = Files.createTempDirectory("aitradx-unverified-cache").toFile()
        try {
            source.writeText("unverified model container")
            val digest = MessageDigest.getInstance("SHA-256").digest(source.readBytes())
                .joinToString("") { "%02x".format(it) }
            listOf(ModelFormat.MLC, ModelFormat.LITERT, ModelFormat.UNKNOWN).forEach { format ->
                val artifact = ModelArtifact("unverified-$format", "Unverified $format", format,
                    source.absolutePath, source.length(), digest)
                assertFailsWith<IllegalArgumentException> { VerifiedFileArtifactStager(cache).stage(artifact) }
            }
            assertEquals(0L, cache.listFiles()?.size?.toLong() ?: 0L)
        } finally {
            source.delete()
            cache.deleteRecursively()
        }
    }

    @Test fun rejectsMissingOrInsufficientMemoryEstimateBeforeBackendLoad() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, null, 1_000, false) }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals("IllegalArgumentException", runtime.state.value.lastErrorCode)
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, estimate(), 35, false) }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(0, backend.loadCalls)
        }
    }

    @Test fun cleansPartiallyInitializedBackendWhenLoadFails() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply { failLoad = true }
            val runtime = runtime(backend, cache)
            assertFailsWith<IllegalStateException> { runtime.load(artifact, estimate(), 1_000, false) }
            assertFalse(backend.loaded)
            assertFailsWith<IllegalStateException> { runtime.generate("hello", 2) }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals("IllegalStateException", runtime.state.value.lastErrorCode)
        }
    }

    @Test fun retainsRetryableOwnershipWhenPartialLoadCleanupFails() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply {
                failLoad = true
                failUnload = true
            }
            val runtime = runtime(backend, cache)
            assertFailsWith<IllegalStateException> {
                runtime.load(artifact, estimate(), 1_000, false)
            }
            assertTrue(backend.loaded)
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertFailsWith<IllegalStateException> { runtime.generate("must not run", 4) }

            backend.failUnload = false
            backend.failLoad = false
            runtime.load(artifact, estimate(), 1_000, false)
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            runtime.unload()
            assertFalse(backend.loaded)
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            assertNull(runtime.state.value.activeModelId)
        }
    }

    @Test fun retainsRetryableOwnershipWhenPreviousModelRestoreCleanupFails() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            backend.failOnLoadCalls = setOf(2, 3)
            backend.failUnloadOnCall = 3
            assertFailsWith<IllegalStateException> {
                runtime.load(artifact.copy(id = "replacement", displayName = "Replacement"), estimate(), 1_000, false)
            }
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
            assertFailsWith<IllegalStateException> { runtime.generate("must not run", 4) }

            backend.failUnloadOnCall = null
            runtime.unload()
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            assertFalse(backend.loaded)
        }
    }

    @Test fun restoresPreviousModelWhenReplacementFailsToLoad() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)
            backend.failOnLoadCall = 2
            assertFailsWith<IllegalStateException> {
                runtime.load(artifact.copy(id = "replacement", displayName = "Replacement"), estimate(), 1_000, false)
            }
            assertEquals("ok", runtime.generate("still available", 8))
            assertTrue(backend.loaded)
            assertEquals(artifact.id, backend.lastLoadedArtifact?.id)
            assertEquals(3, backend.loadCalls)
            assertEquals(ModelRuntimePhase.READY, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)
        }
    }

    @Test fun retainsModelOwnershipWhenNativeUnloadFailsAndAllowsRetry() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply { failUnload = true }
            val runtime = runtime(backend, cache)
            runtime.load(artifact, estimate(), 1_000, false)

            assertFailsWith<IllegalStateException> { runtime.unload() }

            assertTrue(backend.loaded)
            assertEquals(ModelRuntimePhase.FAILED, runtime.state.value.phase)
            assertEquals(artifact.id, runtime.state.value.activeModelId)

            backend.failUnload = false
            runtime.unload()

            assertFalse(backend.loaded)
            assertEquals(ModelRuntimePhase.IDLE, runtime.state.value.phase)
            assertNull(runtime.state.value.activeModelId)
        }
    }

    @Test fun rejectsGenerationWithoutModel() {
        val cache = Files.createTempDirectory("aitradx-empty-cache").toFile()
        try {
            assertFailsWith<IllegalStateException> {
                ModelRuntime(emptyMap(), VerifiedFileArtifactStager(cache), ModelMemoryArbiter(0)).generate("hello", 2)
            }
        } finally { cache.deleteRecursively() }
    }

    private fun withArtifact(block: (ModelArtifact, File) -> Unit) {
        val file = File.createTempFile("aitradx-model", ".gguf")
        val cache = Files.createTempDirectory("aitradx-cache").toFile()
        try {
            GgufTestFixture.write(file)
            val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
            block(ModelArtifact("m", "Model", ModelFormat.GGUF, file.absolutePath, file.length(), digest), cache)
        } finally {
            file.delete()
            cache.deleteRecursively()
        }
    }
}
