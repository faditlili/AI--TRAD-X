package com.aitradx.model

enum class ModelRuntimePhase { IDLE, LOADING, READY, GENERATING, UNLOADING, FAILED }

/** Observable runtime telemetry. Importing an artifact never means the model is READY. */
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
        require(updatedAtMillis >= 0)
        require(!inferenceInProgress || activeModelId != null)
        require(!inferenceInProgress || phase == ModelRuntimePhase.GENERATING)
        require(phase != ModelRuntimePhase.GENERATING || (activeModelId != null && inferenceInProgress))
        require(phase != ModelRuntimePhase.READY || activeModelId != null)
        require(phase != ModelRuntimePhase.UNLOADING || activeModelId != null)
        require(phase != ModelRuntimePhase.IDLE ||
            (activeModelId == null && allocatedBytes == 0L && !inferenceInProgress))
        require(phase != ModelRuntimePhase.FAILED || lastErrorCode != null)
    }
}
