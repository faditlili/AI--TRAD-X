package com.aitradx.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.os.PowerManager
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.device.AndroidDeviceMonitor
import com.aitradx.model.GgufModelMemoryEstimator
import com.aitradx.model.ModelArtifact
import com.aitradx.model.ModelRuntimePhase
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.MarketIntelligenceSnapshot
import com.aitradx.quant.CrossAssetRiskSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.aitradx.app.data.MarketWatchlistRepository
import com.aitradx.app.data.model.ModelLibraryEntry
import com.aitradx.app.data.model.ModelLibraryRepository
import com.aitradx.app.ui.components.AIAdvisoryCard
import com.aitradx.app.ui.components.GlassCard
import com.aitradx.app.ui.components.ModelStatusCard
import kotlinx.coroutines.launch

@Composable
fun AiStudioScreen() {
    val context = LocalContext.current
    val repository = remember(context) { ModelLibraryRepository(context) }
    val marketRepository = remember(context) { MarketWatchlistRepository(context.applicationContext as AiTradXApplication) }
    val application = context.applicationContext as AiTradXApplication
    val runtime = remember(application) { application.modelRuntime }
    val runtimeState by runtime.state.collectAsStateWithLifecycle()
    val deviceMonitor = remember(context) { AndroidDeviceMonitor(context) }
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    val scope = rememberCoroutineScope()
    var models by remember { mutableStateOf<List<ModelLibraryEntry>>(emptyList()) }
    var status by remember { mutableStateOf("Choose a GGUF file to verify and import it into private app storage.") }
    var importing by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var inferenceOutput by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository) { models = repository.list() }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importing = true
                status = "Copying, hashing and validating GGUF metadata and tensor ranges…"
                try {
                    repository.importGguf(uri)
                    models = repository.list()
                    status = "Import verified: GGUF structure and SHA-256. The model is stored locally and is not loaded until you select Load."
                } catch (failure: Exception) {
                    status = failure.message ?: "Model import failed"
                } finally {
                    importing = false
                }
            }
        }
    }

    val verifiedCount = models.count { it.integrityVerified }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("AI Studio", style = MaterialTheme.typography.headlineLarge)
        ModelStatusCard(
            if (verifiedCount > 0) "$verifiedCount structurally verified GGUF model(s)" else "No verified model",
            runtimeState.phase.name,
            runtimeState.activeModelId?.let { "Loaded model · $it" } ?: "Native backend idle · import does not imply readiness",
            Modifier.fillMaxWidth()
        )
        AIAdvisoryCard(
            when (runtimeState.phase) {
                ModelRuntimePhase.READY -> "A verified GGUF model is loaded in the native inference runtime."
                ModelRuntimePhase.GENERATING -> "The native model is actively generating output."
                ModelRuntimePhase.LOADING -> "The native model is being loaded after integrity and device-budget checks."
                ModelRuntimePhase.UNLOADING -> "Native model resources are being released."
                ModelRuntimePhase.FAILED -> "Native model runtime failed; inference is unavailable."
                ModelRuntimePhase.IDLE -> "Import a GGUF file, then load it after memory, thermal and power checks pass."
            },
            "Import validates GGUF structure and SHA-256. Loading additionally requires trusted architecture dimensions and a conservative device-memory estimate. Model output is advisory only and can never authorize an order.",
            Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    generating = true
                    status = "Refreshing verified closed-candle data for local model analysis…"
                    inferenceOutput = null
                    try {
                        val watchlist = withContext(Dispatchers.IO) { marketRepository.refresh() }
                        val btc = requireNotNull(
                            watchlist.instruments.firstOrNull { it.symbol == "BTCUSDT" }?.analysis
                                ?.takeIf { it.status == AnalysisDataStatus.READY }
                        ) {
                            "BTCUSDT market data is not fresh and verified; local analysis was blocked."
                        }
                        val prompt = buildLocalMarketAdvisoryPrompt(btc, watchlist.crossAssetRisk)
                        val generated = withContext(Dispatchers.IO) { runtime.generate(prompt, 384) }
                        require(generated.isNotBlank()) { "The local model returned an empty response." }
                        inferenceOutput = generated.take(12_000)
                        status = "Local inference completed. Output is advisory only and cannot authorize a trade."
                    } catch (failure: Exception) {
                        status = failure.message ?: "Local inference failed"
                    } finally {
                        generating = false
                    }
                }
            },
            enabled = !importing && !generating && runtimeState.phase == ModelRuntimePhase.READY,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (generating) "Analyzing verified market data…" else "Run local market analysis") }
        inferenceOutput?.let { output ->
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LOCAL MODEL OUTPUT · ADVISORY ONLY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(output, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Generated from a verified closed-candle snapshot. Model output is untrusted commentary; it is not a probability, risk approval, or order instruction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Button(
            onClick = { documentPicker.launch(arrayOf("*/*")) },
            enabled = !importing,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (importing) "Importing…" else "Import GGUF model") }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val canUnloadActiveModel = runtimeState.activeModelId != null &&
            runtimeState.phase in setOf(ModelRuntimePhase.READY, ModelRuntimePhase.FAILED)
        if (canUnloadActiveModel) {
            Button(onClick = {
                scope.launch {
                    importing = true
                    status = "Releasing native model resources…"
                    try {
                        withContext(Dispatchers.IO) { runtime.unload() }
                        status = "Model unloaded; native runtime is idle."
                    } catch (failure: Exception) {
                        status = failure.message ?: "Model unload failed"
                    } finally { importing = false }
                }
            }, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
                Text(if (runtimeState.phase == ModelRuntimePhase.FAILED) "Unload model after runtime fault" else "Unload active model")
            }
        }
        Text("Private model library", style = MaterialTheme.typography.titleMedium)
        if (models.isEmpty()) {
            Text("No models imported. Select a local GGUF file to begin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            models.forEach { model ->
                ModelLibraryCard(
                    model = model,
                    active = runtimeState.activeModelId == model.sha256 &&
                        runtimeState.phase in setOf(ModelRuntimePhase.READY, ModelRuntimePhase.GENERATING, ModelRuntimePhase.FAILED),
                    enabled = !importing && model.integrityVerified &&
                        runtimeState.phase !in setOf(ModelRuntimePhase.LOADING, ModelRuntimePhase.UNLOADING, ModelRuntimePhase.GENERATING) &&
                        !(runtimeState.phase == ModelRuntimePhase.FAILED && runtimeState.activeModelId != null),
                    onLoad = {
                        scope.launch {
                            importing = true
                            status = "Checking device memory, thermal and power budgets before native load…"
                            try {
                                withContext(Dispatchers.IO) {
                                    val estimate = GgufModelMemoryEstimator.estimate(java.io.File(model.localPath))
                                        ?: error("This GGUF file lacks trusted architecture dimensions for a safe memory estimate")
                                    val snapshot = deviceMonitor.capture()
                                    runtime.load(
                                        ModelArtifact(
                                            id = model.sha256,
                                            displayName = model.displayName,
                                            format = model.format,
                                            localPath = model.localPath,
                                            sizeBytes = model.sizeBytes,
                                            sha256 = model.sha256
                                        ),
                                        estimate,
                                        snapshot,
                                        powerManager.isPowerSaveMode
                                    )
                                }
                                status = "Native inference model loaded and runtime reports READY."
                            } catch (failure: Exception) {
                                status = failure.message ?: "Model load rejected"
                            } finally { importing = false }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ModelLibraryCard(model: ModelLibraryEntry, active: Boolean, enabled: Boolean, onLoad: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(model.displayName, style = MaterialTheme.typography.titleMedium)
            val integrity = if (model.integrityVerified) "Structure + SHA-256 verified" else "Integrity check failed"
            Text(
                model.format.name + " · " + (model.sizeBytes / (1024 * 1024)) + " MiB · " + integrity,
                style = MaterialTheme.typography.bodySmall,
                color = if (model.integrityVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text("SHA-256: " + model.sha256, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onLoad, enabled = enabled && !active, modifier = Modifier.fillMaxWidth()) {
                Text(if (active) "Loaded · active runtime" else "Load into native runtime")
            }
        }
    }
}


private fun buildLocalMarketAdvisoryPrompt(
    snapshot: MarketIntelligenceSnapshot,
    crossAssetRisk: CrossAssetRiskSnapshot?
): String {
    val indicators = snapshot.indicators
        .filter { it.valid && it.value?.isFinite() == true }
        .joinToString("\n") { "${it.name}=${it.value}" }
        .take(8_000)
    val riskContext = crossAssetRisk?.let { risk ->
        val benchmarkCorrelations = risk.correlationMatrix[risk.benchmarkSymbol].orEmpty()
            .entries.joinToString(", ") { "${it.key}=${it.value ?: "unavailable"}" }
        "Cross-asset benchmark=${risk.benchmarkSymbol}; correlations: $benchmarkCorrelations"
    } ?: "Cross-asset risk context unavailable; do not infer missing values."
    return """
        You are an on-device market research assistant. Provide an educational, cautious explanation only.
        Never issue an order instruction, claim certainty, invent prices, or present consensus as a probability.
        Explicitly mention uncertainty and any blocked reasons. If evidence is mixed, say so.
        Symbol: ${snapshot.symbol}
        Interval: ${snapshot.interval}
        Snapshot timestamp (UTC epoch ms): ${snapshot.asOfMillis}
        Data status: ${snapshot.status}
        Market regime: ${snapshot.regime.regime}
        Rule confluence direction: ${snapshot.confluence.direction}
        Rule agreement score (not probability): ${snapshot.confluence.agreementScore}
        Strategy blocks: ${snapshot.confluence.blockedReasons.joinToString("; ").take(2000)}
        Indicators:
        $indicators
        $riskContext
        Explain what the indicators suggest, what they do not establish, and which additional confirmation would be needed.
    """.trimIndent().take(24_000)
}
