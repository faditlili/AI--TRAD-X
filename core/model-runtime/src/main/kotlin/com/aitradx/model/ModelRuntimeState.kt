package com.aitradx.model

enum class ModelRuntimePhase { IDLE, LOADING, READY, GENERATING, UNLOADING, FAILED }

/** Observable, truthful runtime telemetry; import alone never means READY. */
data class ModelRuntimeState(
    val activeModelId: String?,
    val allocatedBytes: Long,
    val inferenceInProgress: Boolean,
    val lastErrorCode: String?,
    val phase: ModelRuntimePhase = if (activeModelId == null) ModelRuntimePhase.IDLE else ModelRuntimePhase.READY,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    init {
        require(allocatedBytes >= 0)
        require(!inferenceInProgress || activeModelId != null)
        require(phase != ModelRuntimePhase.GENERATING || inferenceInProgress)
        require(phase != ModelRuntimePhase.IDLE || activeModelId == null)
    }
}
