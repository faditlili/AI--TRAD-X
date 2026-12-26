package com.aitradx.model

import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakeBackend : ModelBackend {
    override val format = ModelFormat.GGUF
    var loaded = false
    var failLoad = false
    var loadCalls = 0
    override fun load(artifact: ModelArtifact, memoryBudgetBytes: Long) {
        loadCalls++
        loaded = true
        if (failLoad) error("native initialization failed")
    }
    override fun generate(prompt: String, maxTokens: Int) = "ok"
    override fun unload() { loaded = false }
}

class ModelRuntimeTest {
    @Test
    fun loadsGeneratesAndUnloadsVerifiedArtifact() {
        withArtifact { artifact ->
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend))
            runtime.load(artifact, artifact.sizeBytes + 100)
            assertEquals("ok", runtime.generate("hello", 10))
            runtime.unload()
            assertFalse(backend.loaded)
        }
    }

    @Test
    fun rejectsModifiedArtifactBeforeBackendLoad() {
        withArtifact { artifact ->
            File(artifact.localPath).writeText("tampered")
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend))
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, 1_000) }
            assertEquals(0, backend.loadCalls)
        }
    }

    @Test
    fun rejectsArtifactLargerThanGrantedBudget() {
        withArtifact { artifact ->
            val backend = FakeBackend()
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend))
            assertFailsWith<IllegalArgumentException> { runtime.load(artifact, artifact.sizeBytes - 1) }
            assertEquals(0, backend.loadCalls)
        }
    }

    @Test
    fun cleansPartiallyInitializedBackendWhenLoadFails() {
        withArtifact { artifact ->
            val backend = FakeBackend().apply { failLoad = true }
            val runtime = ModelRuntime(mapOf(ModelFormat.GGUF to backend))
            assertFailsWith<IllegalStateException> { runtime.load(artifact, 1_000) }
            assertFalse(backend.loaded)
            assertFailsWith<IllegalStateException> { runtime.generate("hello", 2) }
        }
    }

    @Test
    fun rejectsGenerationWithoutModel() {
        assertFailsWith<IllegalStateException> { ModelRuntime(emptyMap()).generate("hello", 2) }
    }

    private fun withArtifact(block: (ModelArtifact) -> Unit) {
        val file = File.createTempFile("aitradx-model", ".gguf")
        try {
            file.writeBytes("verified-model-fixture".toByteArray())
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            block(ModelArtifact("m", "Model", ModelFormat.GGUF, file.absolutePath, file.length(), digest))
        } finally {
            file.delete()
        }
    }
}
