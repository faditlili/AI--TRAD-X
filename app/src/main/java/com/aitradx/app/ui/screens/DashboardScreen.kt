package com.aitradx.app.ui.screens

import android.os.PowerManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.MarketIntelligenceRepository
import com.aitradx.app.device.AndroidDeviceMonitor
import com.aitradx.app.ui.components.AIAdvisoryCard
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.MetricCard
import com.aitradx.app.ui.components.ProVitalIndicatorsCard
import com.aitradx.app.ui.components.RiskStatusCard
import com.aitradx.app.ui.components.SectionHeader
import com.aitradx.device.DeviceSnapshot
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.MarketIntelligenceSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

private const val DEVICE_REFRESH_INTERVAL_MILLIS = 15_000L
private const val MARKET_REFRESH_INTERVAL_MILLIS = 60_000L

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val deviceMonitor = remember(context) { AndroidDeviceMonitor(context) }
    val marketRepository = remember(context) {
        MarketIntelligenceRepositoryProvider(context.applicationContext as AiTradXApplication)
    }
    val deviceSnapshot by produceState<DeviceSnapshot?>(
        initialValue = null, key1 = deviceMonitor, key2 = lifecycleOwner
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = runCatching { deviceMonitor.capture() }.getOrNull()
                delay(DEVICE_REFRESH_INTERVAL_MILLIS)
            }
        }
    }
    val marketSnapshot by produceState<MarketIntelligenceSnapshot?>(
        initialValue = null, key1 = marketRepository, key2 = lifecycleOwner
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = runCatching { marketRepository.refresh() }.getOrNull()
                delay(MARKET_REFRESH_INTERVAL_MILLIS)
            }
        }
    }

    val ready = marketSnapshot?.status == AnalysisDataStatus.READY
    val regime = marketSnapshot?.regime?.regime?.takeIf { ready }?.name?.replace('_', ' ')
    val atrPercent = marketSnapshot?.indicators?.firstOrNull { it.name == "ATR_PERCENT" }?.value
    val volatility = atrPercent?.let { "%.2f%% ATR".format(java.util.Locale.US, it) }
    val coverage = marketSnapshot?.let { "${it.candleCount}/240 candles" }?.takeIf { ready }
    val signal = marketSnapshot?.confluence
    val signalText = when {
        !ready -> "Waiting for verified market history."
        signal?.direction == com.aitradx.strategy.Direction.NEUTRAL ->
            "No strategy consensus · no advisory direction."
        else -> "${signal?.direction?.name?.replace('_', ' ')} · agreement %.0f%%".format(
            java.util.Locale.US, (signal?.agreementScore ?: 0.0) * 100.0
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("AI-TRAD-X", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Quantitative intelligence · On-device", color = MaterialTheme.colorScheme.onSurfaceVariant)

        RiskStatusCard(
            "PROTECTION STATUS",
            "Paper-first mode. Live order execution is disabled.",
            false,
            Modifier.fillMaxWidth()
        )

        SectionHeader("Market pulse")
        ProVitalIndicatorsCard(
            regime = regime,
            breadth = null,
            volatility = volatility,
            coverage = coverage,
            dataStatus = when {
                ready -> "VERIFIED · BTCUSDT"
                marketSnapshot?.status == AnalysisDataStatus.STALE -> "STALE DATA"
                marketSnapshot?.status == AnalysisDataStatus.INVALID -> "DATA REJECTED"
                else -> "AWAITING VERIFIED FEED"
            },
            modifier = Modifier.fillMaxWidth()
        )
        AIAdvisoryCard(
            summary = signalText,
            warning = "Rule-based strategy confluence only. Not a probability, guarantee, or order instruction.",
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Quant engine")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                "RSI · 14",
                indicatorValue(marketSnapshot, "RSI_14"),
                "Wilder momentum",
                Modifier.weight(1f)
            )
            MetricCard(
                "ADX · 14",
                indicatorValue(marketSnapshot, "ADX_14"),
                "Trend strength",
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                "MACD histogram",
                marketSnapshot?.macdHistogram?.let { "%.4f".format(java.util.Locale.US, it) } ?: "—",
                "12 / 26 / 9",
                Modifier.weight(1f)
            )
            MetricCard(
                "VWAP",
                indicatorValue(marketSnapshot, "VWAP"),
                "Volume weighted",
                Modifier.weight(1f)
            )
        }

        SectionHeader("System overview")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                "Market feed",
                if (ready) "Connected" else "Unavailable",
                marketSnapshot?.let { it.status.name } ?: "No verified snapshot",
                Modifier.weight(1f)
            )
            MetricCard("Local models", "Not reported", "Runtime state not connected", Modifier.weight(1f))
        }

        SectionHeader("Device status")
        DeviceHealthCard(
            memory = deviceSnapshot?.memorySummary() ?: "Awaiting snapshot",
            thermal = deviceSnapshot?.thermalSummary() ?: "Unavailable",
            network = deviceSnapshot?.networkSummary() ?: "Unavailable",
            battery = deviceSnapshot?.batterySummary() ?: "Unavailable",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun indicatorValue(snapshot: MarketIntelligenceSnapshot?, name: String): String =
    snapshot?.indicators?.firstOrNull { it.name == name }?.value
        ?.let { "%.2f".format(java.util.Locale.US, it) } ?: "—"

private class MarketIntelligenceRepositoryProvider(application: AiTradXApplication) {
    private val database = application.database()
    @Volatile private var repository: MarketIntelligenceRepository? = null

    suspend fun refresh(): MarketIntelligenceSnapshot {
        val db = withContext(Dispatchers.IO) { database.get() }
        val sharedRepository = repository ?: synchronized(this) {
            repository ?: MarketIntelligenceRepository(db).also { repository = it }
        }
        return sharedRepository.refresh()
    }
}

private fun DeviceSnapshot.memorySummary(): String {
    val available = availableMemoryBytes ?: return "Unavailable"
    val total = totalMemoryBytes
    return if (total == null) "${available.toMegabytes()} MB available"
    else "${available.toMegabytes()} / ${total.toMegabytes()} MB available"
}
private fun DeviceSnapshot.thermalSummary(): String {
    val status = thermalStatus ?: return "Unsupported"
    return when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
        else -> "Unknown ($status)"
    }
}
private fun DeviceSnapshot.networkSummary(): String {
    if (networkTransport.isEmpty()) return "Offline"
    val transports = networkTransport.sortedBy { it.name }.joinToString(" + ") {
        when (it) {
            com.aitradx.device.NetworkTransport.WIFI -> "Wi-Fi"
            com.aitradx.device.NetworkTransport.CELLULAR -> "Mobile"
            com.aitradx.device.NetworkTransport.ETHERNET -> "Ethernet"
            com.aitradx.device.NetworkTransport.VPN -> "VPN"
            com.aitradx.device.NetworkTransport.OTHER -> "Other"
        }
    }
    return if (validatedInternet) "$transports · Internet verified" else "$transports · Not validated"
}
private fun DeviceSnapshot.batterySummary(): String {
    val percentage = batteryPercent?.let { "$it%" } ?: return "Unavailable"
    return when (isCharging) {
        true -> "$percentage · Charging"
        false -> "$percentage · Not charging"
        null -> "$percentage · Charge state unavailable"
    }
}
private fun Long.toMegabytes(): Long = this / (1024L * 1024L)
