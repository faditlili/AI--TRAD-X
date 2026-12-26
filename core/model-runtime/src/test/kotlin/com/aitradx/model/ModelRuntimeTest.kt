package com.aitradx.model

import java.io.File
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakeBackend : ModelBackend {
    override val format = ModelFormat.GGUF
    var loaded = false
    var failLoad = false
    var failOnLoadCall: Int? = null
    var loadCalls = 0
    var lastLoadedArtifact: ModelArtifact? = null
    override fun load(artifact: ModelArtifact, memoryBudgetBytes: Long) {
        loadCalls++
        lastLoadedArtifact = artifact
        loaded = true
        if (failLoad || loadCalls == failOnLoadCall) error("native initialization failed")
    }
    override fun generate(prompt: String, maxTokens: Int) = "ok"
    override fun unload() { loaded = false }
}

class ModelRuntimeTest {
    @Test
    fun loadsGeneratesAndUnloadsVerifiedStagedArtifact() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            runtime.load(artifact, artifact.sizeBytes + 100)
            assertEquals("ok", runtime.generate("hello", 10))
            assertTrue(File(backend.lastLoadedArtifact!!.localPath).canonicalPath.startsWith(cache.canonicalPath))
            runtime.unload()
            assertFalse(backend.loaded)
        }
    }

    @Test
    fun sourceMutationAfterStagingDoesNotChangeBackendInput() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val staged = stager.stage(artifact)
            File(artifact.localPath).writeText("tampered-after-stage")
            assertTrue(ModelArtifactVerifier.verify(File(staged.localPath), artifact.sha256))
            val backend = FakeBackend()
            ModelRuntime(mapOf(ModelFormat.GGUF to backend), stager).load(artifact, 1_000)
            assertEquals(staged.localPath, backend.lastLoadedArtifact!!.localPath)
        }
    }

    @Test
    fun reusesVerifiedCacheEvenWhenOriginalSourceIsGone() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val first = stager.stage(artifact)
            File(artifact.localPath).delete()
            val second = stager.stage(artifact)
            assertEquals(first.localPath, second.localPath)
            assertTrue(ModelArtifactVerifier.verify(File(second.localPath), artifact.sha256))
        }
    }

    @Test
    fun rejectsCorruptedExistingCacheEntry() {
        withArtifact { artifact, cache ->
            val stager = VerifiedFileArtifactStager(cache)
            val staged = stager.stage(artifact)
            File(staged.localPath).setWritable(true, true)
            File(staged.localPath).writeText("corrupt")
            assertFailsWith<IllegalArgumentException> { stager.stage(artifact) }
        }
    }

    @Test
    fun rejectsModifiedArtifactBeforeBackendLoad() {
        withArtifact { artifact, cache ->
            File(artifact.localPath).writeText("tampered")
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, 1_000) }
            assertEquals(0, backend.loadCalls)
        }
    }

    @Test
    fun rejectsFormatsWithoutDedicatedVerifiedParsers() {
        val source = File.createTempFile("aitradx-unverified-model", ".bin")
        val cache = Files.createTempDirectory("aitradx-unverified-cache").toFile()
        try {
            source.writeText("unverified model container")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(source.readBytes()).joinToString("") { "%02x".format(it) }
            listOf(ModelFormat.MLC, ModelFormat.LITERT, ModelFormat.UNKNOWN).forEach { format ->
                val artifact = ModelArtifact(
                    id = "unverified-$format",
                    displayName = "Unverified $format",
                    format = format,
                    localPath = source.absolutePath,
                    sizeBytes = source.length(),
                    sha256 = digest
                )
                assertFailsWith<IllegalArgumentException> {
                    VerifiedFileArtifactStager(cache).stage(artifact)
                }
            }
            assertEquals(0L, cache.listFiles()?.size?.toLong() ?: 0L)
        } finally {
            source.delete()
            cache.deleteRecursively()
        }
    }

    @Test
    fun rejectsArtifactLargerThanGrantedBudget() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, artifact.sizeBytes - 1) }
            assertEquals(0, backend.loadCalls)
        }
    }

    @Test
    fun cleansPartiallyInitializedBackendWhenLoadFails() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend().apply { failLoad = true }
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            assertFailsWith<IllegalStateException> { runtime.load(artifact, 1_000) }
            assertFalse(backend.loaded)
            assertFailsWith<IllegalStateException> { runtime.generate("hello", 2) }
        }
    }

    @Test
    fun restoresPreviousModelWhenReplacementFailsToLoad() {
        withArtifact { artifact, cache ->
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend), VerifiedFileArtifactStager(cache))
            val budget = artifact.sizeBytes + 100
            runtime.load(artifact, budget)
            backend.failOnLoadCall = 2

            assertFailsWith<IllegalStateException> {
                runtime.load(artifact.copy(id = "replacement", displayName = "Replacement"), budget)
            }

            assertEquals("ok", runtime.generate("still available", 8))
            assertTrue(backend.loaded)
            assertEquals(artifact.id, backend.lastLoadedArtifact?.id)
            assertEquals(3, backend.loadCalls)
        }
    }

    @Test
    fun rejectsGenerationWithoutModel() {
        assertFailsWith<IllegalStateException> {
            ModelRuntime(emptyMap(), VerifiedFileArtifactStager(Files.createTempDirectory("aitradx-empty-cache").toFile())).generate("hello", 2)
        }
    }

    private fun withArtifact(block: (ModelArtifact, File) -> Unit) {
        val file = File.createTempFile("aitradx-model", ".gguf")
        val cache = Files.createTempDirectory("aitradx-cache").toFile()
        try {
            file.writeBytes(
                ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
                    .put("GGUF".toByteArray(Charsets.US_ASCII))
                    .putInt(3)
                    .putLong(1)
                    .putLong(1)
                    .putLong(0)
                    .array()
            )
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            block(ModelArtifact("m", "Model", ModelFormat.GGUF, file.absolutePath, file.length(), digest), cache)
        } finally {
            file.delete()
            cache.deleteRecursively()
        }
    }
}
