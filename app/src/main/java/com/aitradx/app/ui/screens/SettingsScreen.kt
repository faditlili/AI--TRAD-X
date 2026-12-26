package com.aitradx.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.security.DatabaseKeyVault
import com.aitradx.app.device.AndroidConnectivityObserver
import com.aitradx.app.device.AndroidDeviceMonitor
import com.aitradx.app.device.NetworkStateListener
import com.aitradx.app.service.MarketStreamForegroundService
import com.aitradx.device.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.SecurityStatusCard

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as AiTradXApplication }
    val vaultHardwareBacked by produceState<Boolean?>(initialValue = null, key1 = app) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                app.database().get(30, TimeUnit.SECONDS)
                DatabaseKeyVault(app).isWrappingKeyHardwareBacked()
            }.getOrNull()
        }
    }
    val vaultState = when (vaultHardwareBacked) {
        true -> "Hardware-backed Android Keystore"
        false -> "Software-backed Android Keystore"
        null -> "Keystore backing not verified"
    }
    val deviceMonitor = remember(context) { AndroidDeviceMonitor(context) }
    val snapshot by produceState<DeviceSnapshot?>(initialValue = null, key1 = deviceMonitor) {
        value = withContext(Dispatchers.IO) {
            runCatching { deviceMonitor.capture() }.getOrNull()
        }
    }
    val serviceRunning by MarketStreamForegroundService.running.collectAsStateWithLifecycle()
    val streamHealth by MarketStreamForegroundService.health.collectAsStateWithLifecycle()
    var networkLabel by remember { mutableStateOf("Checking") }
    var validated by remember { mutableStateOf(false) }
    val observer = remember(context) {
        AndroidConnectivityObserver(context, NetworkStateListener { transports, isValidated ->
            networkLabel = if (transports.isEmpty()) "No active network" else transports.joinToString { it.name }
            validated = isValidated
        })
    }
    DisposableEffect(observer) {
        observer.start()
        onDispose { observer.stop() }
    }

    val memory = snapshot?.availableMemoryBytes?.let { "${it / (1024 * 1024)} MB free" } ?: "Unknown"
    val thermal = when (snapshot?.thermalStatus) {
        null -> "Unavailable"
        0 -> "Normal"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        else -> "Shutdown"
    }
    val battery = snapshot?.batteryPercent?.let { "$it%" } ?: "Unknown"

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        SecurityStatusCard(
            vaultState,
            "App-entry PIN/biometric lock is not enforced",
            Modifier.fillMaxWidth()
        )
        Text("Background market feed", style = MaterialTheme.typography.titleLarge)
        Text(
            when {
                !serviceRunning -> "Stopped · the stream runs only after you start it."
                else -> when (streamHealth.phase) {
                    com.aitradx.app.network.MarketStreamPhase.CONNECTED -> "Connected · Binance closed-candle stream is active."
                    com.aitradx.app.network.MarketStreamPhase.CONNECTING -> "Connecting · synchronizing REST history first."
                    com.aitradx.app.network.MarketStreamPhase.DEGRADED -> "Degraded · reconnecting. ${streamHealth.lastError ?: ""}"
                    com.aitradx.app.network.MarketStreamPhase.OFFLINE -> "Offline"
                    com.aitradx.app.network.MarketStreamPhase.UNKNOWN -> "Waiting for connection state."
                }
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { MarketStreamForegroundService.start(context) },
                enabled = !serviceRunning
            ) { Text("Start background feed") }
            OutlinedButton(
                onClick = { MarketStreamForegroundService.stop(context) },
                enabled = serviceRunning
            ) { Text("Stop") }
        }
        Text(
            "The feed uses an ongoing Android notification. Android and device manufacturers may still limit background work; on Android 15, data-sync foreground services have a six-hour limit per 24-hour period. This is not guaranteed 24/7 operation.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DeviceHealthCard(
            memory,
            "Snapshot · $thermal",
            if (validated) "$networkLabel · validated" else "$networkLabel · unvalidated",
            battery,
            Modifier.fillMaxWidth()
        )
        Text(
            "Exchange credentials are not required for public market data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
