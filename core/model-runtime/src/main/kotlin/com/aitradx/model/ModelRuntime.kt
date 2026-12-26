package com.aitradx.model

class ModelRuntime(
    private val backends: Map<ModelFormat, ModelBackend>,
    private val artifactStager: VerifiedFileArtifactStager
) {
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
        require(backends.containsKey(artifact.format)) { "unsupported model format" }

        // Stage and verify a private immutable copy before disturbing the active model.
        val staged = artifactStager.stage(artifact)
        if (active == staged) return

        val previous = active
        active = null
        previous?.let { backends.getValue(it.format).unload() }

        val backend = backends.getValue(staged.format)
        try {
            backend.load(staged, budgetBytes)
            active = staged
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
