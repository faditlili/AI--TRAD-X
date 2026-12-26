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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    val scope = rememberCoroutineScope()
    var models by remember { mutableStateOf<List<ModelLibraryEntry>>(emptyList()) }
    var status by remember { mutableStateOf("Choose a GGUF file to verify and import it into private app storage.") }
    var importing by remember { mutableStateOf(false) }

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
                    status = "Import verified: GGUF structure and SHA-256. Native inference is not installed."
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
            "Inference unavailable",
            "Verified import only · no native backend",
            Modifier.fillMaxWidth()
        )
        AIAdvisoryCard(
            "Local model inference is not connected yet.",
            "Import validates bounded GGUF metadata, tensor descriptors, supported tensor types, offsets, payload bounds and SHA-256. It does not load or execute a model. No imported model is marked READY and no AI output can authorize an order.",
            Modifier.fillMaxWidth()
        )
        Button(
            onClick = { documentPicker.launch(arrayOf("*/*")) },
            enabled = !importing,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (importing) "Importing…" else "Import GGUF model") }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Private model library", style = MaterialTheme.typography.titleMedium)
        if (models.isEmpty()) {
            Text("No models imported. Select a local GGUF file to begin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            models.forEach { model -> ModelLibraryCard(model) }
        }
    }
}

@Composable
private fun ModelLibraryCard(model: ModelLibraryEntry) {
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
        }
    }
}
