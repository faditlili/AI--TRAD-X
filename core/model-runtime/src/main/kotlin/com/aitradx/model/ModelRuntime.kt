package com.aitradx.model

import java.io.File

class ModelRuntime(private val backends: Map<ModelFormat, ModelBackend>) {
    private var active: ModelArtifact? = null

    init {
        require(backends.all { (format, backend) -> format == backend.format }) {
            "Backend registry key must match backend format"
        }
    }

    @Synchronized
    fun load(artifact: ModelArtifact, budgetBytes: Long) {
        require(budgetBytes > 0)
        require(artifact.sizeBytes <= budgetBytes) { "Model artifact exceeds the granted memory budget" }
        val backend = backends[artifact.format] ?: error("unsupported model format")
        if (active == artifact) return

        // Verify the complete artifact before releasing the currently loaded model.
        val file = File(artifact.localPath)
        require(file.isFile && file.canRead()) { "model artifact is not a readable local file" }
        require(file.length() == artifact.sizeBytes) { "model artifact size mismatch" }
        require(ModelArtifactVerifier.verify(file, artifact.sha256)) { "model artifact checksum mismatch" }

        val previous = active
        active = null
        previous?.let { backends.getValue(it.format).unload() }

        try {
            backend.load(artifact, budgetBytes)
            active = artifact
        } catch (failure: Throwable) {
            // Native backends may allocate partially before failing; best-effort cleanup is mandatory.
            runCatching { backend.unload() }
            active = null
            throw failure
        }
    }

    @Synchronized
    fun generate(prompt: String, maxTokens: Int): String {
        require(prompt.isNotBlank() && maxTokens > 0)
        val artifact = active ?: error("no model loaded")
        return backends.getValue(artifact.format).generate(prompt, maxTokens)
    }

    @Synchronized
    fun unload() {
        val artifact = active ?: return
        try {
            backends.getValue(artifact.format).unload()
        } finally {
            active = null
        }
    }
}
