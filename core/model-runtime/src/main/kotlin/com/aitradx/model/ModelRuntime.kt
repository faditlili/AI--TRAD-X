package com.aitradx.model

import com.aitradx.device.DeviceSnapshot
import com.aitradx.device.ModelSchedulingPolicy
import com.aitradx.device.PowerBudget
import com.aitradx.device.RuntimeBudget

class ModelRuntime(
    private val backends: Map<ModelFormat, ModelBackend>,
    private val artifactStager: VerifiedFileArtifactStager,
    private val memoryArbiter: ModelMemoryArbiter = ModelMemoryArbiter(),
    private val schedulingPolicy: ModelSchedulingPolicy = ModelSchedulingPolicy()
) {
    private var active: ModelArtifact? = null
    private var activeBudgetBytes: Long? = null

    init {
        require(backends.all { (format, backend) -> format == backend.format }) {
            "Backend registry key must match backend format"
        }
    }

    /**
     * Compatibility path for callers with a raw memory observation.
     * New Android call sites should use the DeviceSnapshot overload so thermal,
     * battery-saver and conservative runtime-budget gates are applied.
     */
    @Synchronized
    fun load(
        artifact: ModelArtifact,
        estimate: ModelMemoryEstimate?,
        availableMemoryBytes: Long,
        allowGpu: Boolean
    ) {
        val decision = memoryArbiter.decide(availableMemoryBytes, estimate, allowGpu)
        loadAfterDecision(artifact, decision)
    }

    /** Device-aware load path. Missing telemetry fails closed. */
    @Synchronized
    fun load(
        artifact: ModelArtifact,
        estimate: ModelMemoryEstimate?,
        snapshot: DeviceSnapshot,
        powerSaveMode: Boolean
    ) {
        val available = snapshot.availableMemoryBytes
            ?: throw IllegalArgumentException("available device memory telemetry unavailable")
        val thermal = snapshot.thermalStatus
            ?: throw IllegalArgumentException("device thermal telemetry unavailable")
        require(schedulingPolicy.mayStart(snapshot, powerSaveMode)) {
            "device scheduling policy blocks model load"
        }
        val power = PowerBudget(snapshot.batteryPercent, snapshot.isCharging, powerSaveMode)
        require(power.allowHeavyInference()) { "power policy blocks heavy inference" }
        val budget = RuntimeBudget.conservative(available, thermal)
        require(!budget.pauseBackgroundInference) {
            "thermal policy pauses background inference"
        }
        val decision = memoryArbiter.decideWithinBudget(
            budget.maxModelMemoryBytes,
            estimate,
            budget.allowGpu
        )
        loadAfterDecision(artifact, decision)
    }

    private fun loadAfterDecision(artifact: ModelArtifact, decision: ModelLoadDecision) {
        require(backends.containsKey(artifact.format)) { "unsupported model format" }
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
