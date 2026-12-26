package com.aitradx.model

import com.aitradx.device.DeviceSnapshot
import com.aitradx.device.ModelSchedulingPolicy
import com.aitradx.device.PowerBudget
import com.aitradx.device.RuntimeBudget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Serializes backend access and publishes lifecycle telemetry to observers. */
class ModelRuntime(
    private val backends: Map<ModelFormat, ModelBackend>,
    private val artifactStager: VerifiedFileArtifactStager,
    private val memoryArbiter: ModelMemoryArbiter = ModelMemoryArbiter(),
    private val schedulingPolicy: ModelSchedulingPolicy = ModelSchedulingPolicy()
) {
    private var active: ModelArtifact? = null
    private var activeBudgetBytes: Long? = null
    private val mutableState = MutableStateFlow(ModelRuntimeState(null, 0L, false, null))
    val state: StateFlow<ModelRuntimeState> = mutableState.asStateFlow()

    init {
        require(backends.all { (format, backend) -> format == backend.format }) {
            "Backend registry key must match backend format"
        }
    }

    private fun publish(
        phase: ModelRuntimePhase,
        error: Throwable? = null,
        inferenceInProgress: Boolean = phase == ModelRuntimePhase.GENERATING
    ) {
        mutableState.value = ModelRuntimeState(
            activeModelId = active?.id,
            allocatedBytes = activeBudgetBytes ?: 0L,
            inferenceInProgress = inferenceInProgress,
            lastErrorCode = error?.javaClass?.simpleName,
            phase = phase
        )
    }

    /** Compatibility path for tests and controlled callers; Android must use device telemetry. */
    @Synchronized
    fun load(artifact: ModelArtifact, estimate: ModelMemoryEstimate?, availableMemoryBytes: Long, allowGpu: Boolean) {
        val beforeAttempt = mutableState.value
        try {
            val decision = memoryArbiter.decide(availableMemoryBytes, estimate, allowGpu)
            loadAfterDecision(artifact, decision)
        } catch (failure: Throwable) {
            if (mutableState.value === beforeAttempt) publishRejectedLoad(failure)
            throw failure
        }
    }

    /** Device-aware load path. Missing or unsafe telemetry fails closed and is observable. */
    @Synchronized
    fun load(artifact: ModelArtifact, estimate: ModelMemoryEstimate?, snapshot: DeviceSnapshot, powerSaveMode: Boolean) {
        val beforeAttempt = mutableState.value
        try {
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
            require(!budget.pauseBackgroundInference) { "thermal policy pauses background inference" }
            val decision = memoryArbiter.decideWithinBudget(budget.maxModelMemoryBytes, estimate, budget.allowGpu)
            loadAfterDecision(artifact, decision)
        } catch (failure: Throwable) {
            if (mutableState.value === beforeAttempt) publishRejectedLoad(failure)
            throw failure
        }
    }

    /** Keep an already active model READY if a replacement request is rejected. */
    private fun publishRejectedLoad(failure: Throwable) {
        val currentPhase = mutableState.value.phase
        val nextPhase = when {
            active == null -> ModelRuntimePhase.FAILED
            currentPhase == ModelRuntimePhase.FAILED -> ModelRuntimePhase.FAILED
            else -> ModelRuntimePhase.READY
        }
        publish(nextPhase, failure)
    }

    private fun loadAfterDecision(artifact: ModelArtifact, decision: ModelLoadDecision) {
        require(backends.containsKey(artifact.format)) { "unsupported model format" }
        require(decision.allowed) { decision.reason }
        val phaseBeforeLoad = mutableState.value.phase
        publish(ModelRuntimePhase.LOADING)
        try {
            // Verify and stage an immutable private copy before disturbing the active model.
            val staged = artifactStager.stage(artifact)
            if (active == staged && mutableState.value.phase == ModelRuntimePhase.READY) {
                publish(ModelRuntimePhase.READY)
                return
            }
            val previous = active
            val previousBudget = activeBudgetBytes
            val previousBackend = previous?.let { backends.getValue(it.format) }
            if (previous != null) {
                try {
                    previousBackend!!.unload()
                } catch (failure: Throwable) {
                    // Keep ownership of the previous runtime when native shutdown fails.
                    // The UI can then expose a retryable unload instead of losing track of it.
                    publish(ModelRuntimePhase.FAILED, failure)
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
                publish(ModelRuntimePhase.READY)
            } catch (failure: Throwable) {
                val replacementCleanup = runCatching { backend.unload() }.exceptionOrNull()
                if (replacementCleanup != null) {
                    // A failed cleanup still represents native ownership. Preserve an explicit
                    // identity so the UI/runtime can retry unload instead of orphaning JNI state.
                    failure.addSuppressed(replacementCleanup)
                    active = staged
                    activeBudgetBytes = decision.budgetBytes
                    publish(ModelRuntimePhase.FAILED, failure)
                    throw failure
                }

                var restored = false
                if (previous != null && previousBudget != null && previousBackend != null) {
                    runCatching { previousBackend.load(previous, previousBudget) }
                        .onSuccess {
                            active = previous
                            activeBudgetBytes = previousBudget
                            restored = true
                        }
                        .onFailure { restoreFailure ->
                            failure.addSuppressed(restoreFailure)
                            val restoreCleanup = runCatching { previousBackend.unload() }.exceptionOrNull()
                            if (restoreCleanup != null) {
                                // The previous backend may also have partially initialized.
                                // Keep its identity until native cleanup can be retried.
                                failure.addSuppressed(restoreCleanup)
                                active = previous
                                activeBudgetBytes = previousBudget
                            } else {
                                active = null
                                activeBudgetBytes = null
                            }
                        }
                }
                publish(if (restored) ModelRuntimePhase.READY else ModelRuntimePhase.FAILED, failure)
                throw failure
            }
        } catch (failure: Throwable) {
            if (mutableState.value.lastErrorCode == null) {
                val failurePhase = when {
                    active == null -> ModelRuntimePhase.FAILED
                    phaseBeforeLoad == ModelRuntimePhase.FAILED -> ModelRuntimePhase.FAILED
                    else -> ModelRuntimePhase.READY
                }
                publish(failurePhase, failure)
            }
            throw failure
        }
    }

    @Synchronized
    fun generate(prompt: String, maxTokens: Int): String {
        require(prompt.isNotBlank() && maxTokens > 0)
        val artifact = active ?: error("no model loaded")
        check(mutableState.value.phase == ModelRuntimePhase.READY) {
            "model runtime is not READY; resolve the current runtime fault before inference"
        }
        publish(ModelRuntimePhase.GENERATING)
        return try {
            backends.getValue(artifact.format).generate(prompt, maxTokens).also {
                publish(ModelRuntimePhase.READY)
            }
        } catch (failure: Throwable) {
            publish(ModelRuntimePhase.FAILED, failure)
            throw failure
        }
    }

    @Synchronized
    fun unload() {
        val artifact = active ?: run {
            publish(ModelRuntimePhase.IDLE)
            return
        }
        publish(ModelRuntimePhase.UNLOADING)
        var failure: Throwable? = null
        try {
            backends.getValue(artifact.format).unload()
        } catch (caught: Throwable) {
            failure = caught
            throw caught
        } finally {
            if (failure == null) {
                active = null
                activeBudgetBytes = null
                publish(ModelRuntimePhase.IDLE)
            } else {
                // Preserve the active model identity so cleanup can be retried safely.
                publish(ModelRuntimePhase.FAILED, failure)
            }
        }
    }
}
