package com.aitradx.app.data.model

import com.aitradx.model.ModelArtifact
import com.aitradx.model.ModelFormat
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class LlamatikModelBackendTest {
    private class FakeInference : LlamatikInferencePort {
        var configuredMaxTokens = 0; var contextLength = 0; var threads = 0
        var batchSize = 0; var gpuLayers = -1; var loadedPath: String? = null
        var generatedPrompt: String? = null; var shutdownCount = 0; var loadResult = true
        var loadFailure: RuntimeException? = null
        var shutdownFailuresRemaining = 0
        override fun configure(maxTokens: Int, contextLength: Int, threads: Int, batchSize: Int, gpuLayers: Int) {
            configuredMaxTokens = maxTokens; this.contextLength = contextLength; this.threads = threads
            this.batchSize = batchSize; this.gpuLayers = gpuLayers
        }
        override fun load(modelPath: String): Boolean {
            loadedPath = modelPath
            loadFailure?.let { throw it }
            return loadResult
        }
        override fun generate(prompt: String): String { generatedPrompt = prompt; return "ok" }
        override fun shutdown() {
            shutdownCount++
            if (shutdownFailuresRemaining > 0) {
                shutdownFailuresRemaining--
                throw IllegalStateException("native shutdown failed")
            }
        }
    }

    private fun artifact(file: File) = ModelArtifact("model-test", "test.gguf", ModelFormat.GGUF,
        file.absolutePath, file.length().coerceAtLeast(1L), "a".repeat(64))

    @Test fun loadsCpuOnlyAndGeneratesWithRequestedTokenLimit() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val fake = FakeInference(); val backend = LlamatikModelBackend(fake)
            backend.load(artifact(file), 1024L * 1024 * 1024)
            assertEquals(file.absolutePath, fake.loadedPath); assertEquals(0, fake.gpuLayers)
            assertTrue(fake.threads in 1..4); assertEquals(2048, fake.contextLength)
            assertEquals("ok", backend.generate("analyze", 128)); assertEquals(128, fake.configuredMaxTokens)
            assertEquals("analyze", fake.generatedPrompt); backend.unload(); assertEquals(1, fake.shutdownCount)
        } finally { file.delete() }
    }

    @Test fun failedNativeInitializationDoesNotMarkBackendLoaded() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val fake = FakeInference().apply { loadResult = false }; val backend = LlamatikModelBackend(fake)
            try { backend.load(artifact(file), 1024L); fail("native initialization failure must be propagated") }
            catch (_: IllegalStateException) { }
            try { backend.generate("test", 8); fail("generation must not run after failed load") }
            catch (_: IllegalStateException) { }
            backend.unload(); assertEquals(1, fake.shutdownCount)
        } finally { file.delete() }
    }

    @Test fun releasesNativeResourcesWhenInitializationThrows() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val fake = FakeInference().apply { loadFailure = IllegalStateException("native init threw") }
            val backend = LlamatikModelBackend(fake)
            try { backend.load(artifact(file), 1024L); fail("native initialization exception must propagate") }
            catch (_: IllegalStateException) { }
            backend.unload()
            assertEquals(1, fake.shutdownCount)
        } finally { file.delete() }
    }

    @Test fun retriesNativeShutdownAfterFirstAttemptFails() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val fake = FakeInference().apply { shutdownFailuresRemaining = 1 }
            val backend = LlamatikModelBackend(fake)
            backend.load(artifact(file), 1024L)
            try {
                backend.unload()
                fail("native shutdown failure must be propagated for ModelRuntime retry")
            } catch (_: IllegalStateException) { }
            assertEquals(1, fake.shutdownCount)
            // The backend must still own the native model after failed cleanup.
            try {
                backend.load(artifact(file), 1024L)
                fail("a second model must not load while previous native ownership is unresolved")
            } catch (_: IllegalStateException) { }
            backend.unload()
            assertEquals(2, fake.shutdownCount)
            // Successful cleanup is idempotent; no duplicate native shutdown is issued.
            backend.unload()
            assertEquals(2, fake.shutdownCount)
            backend.load(artifact(file), 1024L)
            backend.unload()
            assertEquals(3, fake.shutdownCount)
        } finally { file.delete() }
    }

    @Test fun retainsPartialNativeOwnershipWhenInitializationCleanupFails() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val fake = FakeInference().apply {
                loadResult = false
                shutdownFailuresRemaining = 1
            }
            val backend = LlamatikModelBackend(fake)
            val failure = try {
                backend.load(artifact(file), 1024L)
                fail("native initialization failure must propagate")
                error("unreachable")
            } catch (caught: IllegalStateException) { caught }
            assertEquals(1, failure.suppressed.size)
            assertEquals(1, fake.shutdownCount)
            try {
                backend.load(artifact(file), 1024L)
                fail("unresolved native ownership must block another load")
            } catch (_: IllegalStateException) { }
            try {
                backend.generate("test", 8)
                fail("generation must remain disabled after failed initialization")
            } catch (_: IllegalStateException) { }
            backend.unload()
            assertEquals(2, fake.shutdownCount)
            backend.unload()
            assertEquals(2, fake.shutdownCount)
            fake.loadResult = true
            backend.load(artifact(file), 1024L)
            backend.unload()
            assertEquals(3, fake.shutdownCount)
        } finally { file.delete() }
    }

    @Test fun rejectsUnsafeGenerationLimitsAndBlankPrompts() {
        val file = File.createTempFile("model", ".gguf").apply { writeText("fixture") }
        try {
            val backend = LlamatikModelBackend(FakeInference()); backend.load(artifact(file), 1024L)
            try { backend.generate(" ", 16); fail("blank prompt must fail") } catch (_: IllegalArgumentException) { }
            try { backend.generate("valid", 4097); fail("excessive token count must fail") } catch (_: IllegalArgumentException) { }
        } finally { file.delete() }
    }
}
