package com.aitradx.app.data.model

import com.aitradx.model.ModelArtifact
import com.aitradx.model.ModelBackend
import com.aitradx.model.ModelFormat
import com.llamatik.core.platform.LlamaBridge
import java.io.File

internal interface LlamatikInferencePort {
    fun configure(maxTokens: Int, contextLength: Int, threads: Int, batchSize: Int, gpuLayers: Int)
    fun load(modelPath: String): Boolean
    fun generate(prompt: String): String
    fun shutdown()
}

private class NativeLlamatikInferencePort : LlamatikInferencePort {
    override fun configure(maxTokens: Int, contextLength: Int, threads: Int, batchSize: Int, gpuLayers: Int) {
        LlamaBridge.updateGenerateParams(
            temperature = 0.2f, maxTokens = maxTokens, topP = 0.9f, topK = 40,
            repeatPenalty = 1.12f, contextLength = contextLength, numThreads = threads,
            useMmap = true, flashAttention = false, batchSize = batchSize, gpuLayers = gpuLayers
        )
    }
    override fun load(modelPath: String): Boolean = LlamaBridge.initGenerateModel(modelPath)
    override fun generate(prompt: String): String = LlamaBridge.generate(prompt)
    override fun shutdown() = LlamaBridge.shutdown()
}

/** Adapts native llama.cpp inference to the app existing ModelRuntime contract. */
internal class LlamatikModelBackend(
    private val inference: LlamatikInferencePort = NativeLlamatikInferencePort(),
    private val contextLength: Int = 2048,
    private val batchSize: Int = 256,
    private val gpuLayers: Int = 0
) : ModelBackend {
    override val format: ModelFormat = ModelFormat.GGUF
    @Volatile private var loaded = false
    // True from the moment native initialization is attempted until shutdown succeeds.
    // A failed cleanup must remain owned and retryable even when load() never reached READY.
    @Volatile private var nativeContextMayBeAllocated = false

    init {
        require(contextLength in 512..8192)
        require(batchSize in 32..1024)
        require(gpuLayers >= 0)
    }

    @Synchronized
    override fun load(artifact: ModelArtifact, memoryBudgetBytes: Long) {
        require(artifact.format == ModelFormat.GGUF) { "Llamatik accepts GGUF artifacts only" }
        require(memoryBudgetBytes > 0L) { "model memory budget must be positive" }
        val model = File(artifact.localPath)
        require(model.isFile && model.canRead()) { "verified staged model is not readable" }
        check(!nativeContextMayBeAllocated) { "native model resources are still owned; retry shutdown first" }
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        inference.configure(512, contextLength, threads, batchSize, gpuLayers)
        nativeContextMayBeAllocated = true
        try {
            check(inference.load(model.absolutePath)) { "Llamatik native model initialization failed" }
            loaded = true
        } catch (failure: Throwable) {
            // Native initialization can allocate resources before returning false or throwing.
            // Retain ownership if cleanup itself fails so ModelRuntime can retry it explicitly.
            try {
                inference.shutdown()
                nativeContextMayBeAllocated = false
            } catch (cleanupFailure: Throwable) {
                failure.addSuppressed(cleanupFailure)
            }
            throw failure
        }
    }

    @Synchronized
    override fun generate(prompt: String, maxTokens: Int): String {
        require(prompt.isNotBlank()) { "prompt must not be blank" }
        require(maxTokens in 1..4096) { "maxTokens is outside the supported safety limit" }
        check(loaded) { "no native GGUF model is loaded" }
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        inference.configure(maxTokens, contextLength, threads, batchSize, gpuLayers)
        return inference.generate(prompt)
    }

    @Synchronized
    override fun unload() {
        if (!nativeContextMayBeAllocated) return
        // Keep ownership while native cleanup is failing. ModelRuntime retains the same model
        // identity in FAILED state and must be able to retry this exact backend shutdown.
        // Clear both flags only after the native bridge confirms cleanup returned normally.
        inference.shutdown()
        nativeContextMayBeAllocated = false
        loaded = false
    }
}
