package com.aitradx.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aitradx.app.device.AndroidConnectivityObserver
import com.aitradx.app.device.AndroidDeviceMonitor
import com.aitradx.app.device.NetworkStateListener
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.SecurityStatusCard

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val snapshot = remember(context) { AndroidDeviceMonitor(context).capture() }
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

    val memory = snapshot.availableMemoryBytes?.let { "${it / (1024 * 1024)} MB free" } ?: "Unknown"
    val thermal = when (snapshot.thermalStatus) {
        null -> "Unavailable"
        0 -> "Normal"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        else -> "Shutdown"
    }
    val battery = snapshot.batteryPercent?.let { "$it%" } ?: "Unknown"

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        SecurityStatusCard(
            "Not verified",
            "Not enforced by the database key",
            Modifier.fillMaxWidth()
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
