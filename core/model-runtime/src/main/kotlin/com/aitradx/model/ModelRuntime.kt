package com.aitradx.model

class ModelRuntime(
    private val backends: Map<ModelFormat, ModelBackend>,
    private val artifactStager: VerifiedFileArtifactStager,
    private val memoryArbiter: ModelMemoryArbiter = ModelMemoryArbiter()
) {
    private var active: ModelArtifact? = null
    private var activeBudgetBytes: Long? = null

    init {
        require(backends.all { (format, backend) -> format == backend.format }) {
            "Backend registry key must match backend format"
        }
    }

    @Synchronized
    fun load(
        artifact: ModelArtifact,
        estimate: ModelMemoryEstimate?,
        availableMemoryBytes: Long,
        allowGpu: Boolean
    ) {
        require(backends.containsKey(artifact.format)) { "unsupported model format" }
        val decision = memoryArbiter.decide(availableMemoryBytes, estimate, allowGpu)
        require(decision.allowed) { decision.reason }

        // Stage and verify a private immutable copy before disturbing the active model.
        val staged = artifactStager.stage(artifact)
        if (active == staged) return

        val previous = active
        val previousBudget = activeBudgetBytes
        val previousBackend = previous?.let { backends.getValue(it.format) }
        if (previous != null) {
            try {
                previousBackend!!.unload()
            } catch (failure: Throwable) {
                active = null
                activeBudgetBytes = null
                throw failure
            }
            active = null
            activeBudgetBytes = null
        }

        val backend = backends.getValue(staged.format)
        try {
            backend.load(staged, decision.budgetBytes)
            active = staged
            activeBudgetBytes = decision.budgetBytes
        } catch (failure: Throwable) {
            runCatching { backend.unload() }.onFailure(failure::addSuppressed)
            if (previous != null && previousBudget != null && previousBackend != null) {
                runCatching { previousBackend.load(previous, previousBudget) }
                    .onSuccess {
                        active = previous
                        activeBudgetBytes = previousBudget
                    }
                    .onFailure { restoreFailure ->
                        failure.addSuppressed(restoreFailure)
                        runCatching { previousBackend.unload() }.onFailure(failure::addSuppressed)
                        active = null
                        activeBudgetBytes = null
                    }
            }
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
            activeBudgetBytes = null
        }
    }
}
