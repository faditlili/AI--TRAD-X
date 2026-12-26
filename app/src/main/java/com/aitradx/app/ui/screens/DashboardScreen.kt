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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.service.MarketStreamForegroundService
import com.aitradx.app.data.MarketWatchlistRepository
import com.aitradx.app.data.MarketWatchlistSnapshot
import com.aitradx.app.device.AndroidDeviceMonitor
import com.aitradx.app.ui.components.AIAdvisoryCard
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.MetricCard
import com.aitradx.app.ui.components.MarketWatchlistCard
import com.aitradx.app.ui.components.ProVitalIndicatorsCard
import com.aitradx.app.ui.components.VitalLight
import com.aitradx.app.ui.components.VitalLightState
import com.aitradx.app.ui.components.RiskStatusCard
import com.aitradx.app.ui.components.SectionHeader
import com.aitradx.device.DeviceSnapshot
import com.aitradx.model.ModelRuntimePhase
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.MarketIntelligenceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val DEVICE_REFRESH_INTERVAL_MILLIS = 15_000L
private const val MARKET_REFRESH_INTERVAL_MILLIS = 60_000L

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val app = remember(context) { context.applicationContext as AiTradXApplication }
    val deviceMonitor = remember(context) { AndroidDeviceMonitor(context) }
    val marketRepository = remember(context) { MarketWatchlistRepository(app) }
    val modelRuntime = remember(context) { app.modelRuntime }
    val modelRuntimeState by modelRuntime.state.collectAsStateWithLifecycle()
    val streamHealth by MarketStreamForegroundService.health.collectAsStateWithLifecycle()

    val deviceSnapshot by produceState<DeviceSnapshot?>(
        initialValue = null, key1 = deviceMonitor, key2 = lifecycleOwner
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = withContext(Dispatchers.IO) { runCatching { deviceMonitor.capture() }.getOrNull() }
                delay(DEVICE_REFRESH_INTERVAL_MILLIS)
            }
        }
    }
    val marketSnapshot by produceState<MarketWatchlistSnapshot?>(
        initialValue = null, key1 = marketRepository, key2 = lifecycleOwner
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = runCatching { marketRepository.refresh() }.getOrNull()
                delay(MARKET_REFRESH_INTERVAL_MILLIS)
            }
        }
    }

    val primaryMarket = marketSnapshot?.instruments?.firstOrNull { it.symbol == "BTCUSDT" }?.analysis
    val ready = primaryMarket?.status == AnalysisDataStatus.READY
    // Never surface stale/rejected indicator values as current market intelligence.
    val validatedMarket = primaryMarket?.takeIf { ready }
    val signal = validatedMarket?.confluence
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
            indicators = listOf(
                VitalLight(
                    id = "market-data",
                    title = "Market data",
                    state = when (streamHealth.phase) {
                        com.aitradx.app.network.MarketStreamPhase.CONNECTED -> VitalLightState.HEALTHY
                        com.aitradx.app.network.MarketStreamPhase.CONNECTING -> VitalLightState.ACTIVE
                        com.aitradx.app.network.MarketStreamPhase.DEGRADED -> VitalLightState.DEGRADED
                        com.aitradx.app.network.MarketStreamPhase.OFFLINE -> VitalLightState.OFFLINE
                        com.aitradx.app.network.MarketStreamPhase.UNKNOWN -> VitalLightState.UNKNOWN
                    },
                    detail = when (streamHealth.phase) {
                        com.aitradx.app.network.MarketStreamPhase.CONNECTED ->
                            "Binance kline stream is connected. Closed candles are persisted only after REST gap recovery."
                        com.aitradx.app.network.MarketStreamPhase.CONNECTING ->
                            "Synchronizing verified closed-candle history and establishing the live exchange stream."
                        com.aitradx.app.network.MarketStreamPhase.DEGRADED ->
                            "The live exchange stream is degraded and reconnecting. " + (streamHealth.lastError ?: "No further error detail.")
                        com.aitradx.app.network.MarketStreamPhase.OFFLINE ->
                            "The background market feed is stopped. Start it explicitly from Settings to keep it active outside the dashboard."
                        com.aitradx.app.network.MarketStreamPhase.UNKNOWN ->
                            "The live market stream has not reported a connection state yet."
                    }
                ),
                VitalLight(
                    id = "analysis",
                    title = "Quant analysis",
                    state = when {
                        ready -> VitalLightState.HEALTHY
                        primaryMarket?.status == AnalysisDataStatus.STALE -> VitalLightState.DEGRADED
                        primaryMarket?.status == AnalysisDataStatus.INVALID -> VitalLightState.ERROR
                        else -> VitalLightState.UNKNOWN
                    },
                    detail = when {
                        ready -> "The closed-candle analysis completed and passed its data-quality requirements."
                        primaryMarket?.status == AnalysisDataStatus.STALE -> "Analysis inputs are stale; current indicator values are withheld."
                        primaryMarket?.status == AnalysisDataStatus.INVALID -> "Analysis inputs were rejected by validation."
                        else -> "The analysis engine has not produced a verified result."
                    }
                ),
                VitalLight(
                    id = "risk-analytics",
                    title = "Cross-asset risk",
                    state = when {
                        marketSnapshot?.crossAssetRisk == null -> VitalLightState.UNKNOWN
                        marketSnapshot!!.crossAssetRisk!!.symbols.size < MarketWatchlistSnapshot.MINIMUM_BREADTH_COVERAGE -> VitalLightState.DEGRADED
                        marketSnapshot!!.crossAssetRisk!!.observationsBySymbol.values.count { it >= 20 } < MarketWatchlistSnapshot.MINIMUM_BREADTH_COVERAGE -> VitalLightState.DEGRADED
                        else -> VitalLightState.HEALTHY
                    },
                    detail = marketSnapshot?.crossAssetRisk?.let { risk ->
                        val readySymbols = risk.observationsBySymbol.values.count { it >= 20 }
                        "Cross-asset correlation, beta and volatility analytics use aligned closed-candle returns. " +
                            "$readySymbols of ${risk.symbols.size} instruments have at least 20 valid return observations; " +
                            "snapshot timestamp ${risk.asOfTimestamp}."
                    } ?: "Cross-asset risk analytics are waiting for at least three instruments with sufficient aligned closed-candle history."
                ),
                VitalLight(
                    id = "models",
                    title = "Local models",
                    state = when (modelRuntimeState.phase) {
                        ModelRuntimePhase.READY -> VitalLightState.HEALTHY
                        ModelRuntimePhase.GENERATING -> VitalLightState.ACTIVE
                        ModelRuntimePhase.LOADING, ModelRuntimePhase.UNLOADING -> VitalLightState.DEGRADED
                        ModelRuntimePhase.FAILED -> VitalLightState.ERROR
                        ModelRuntimePhase.IDLE -> VitalLightState.UNKNOWN
                    },
                    detail = when (modelRuntimeState.phase) {
                        ModelRuntimePhase.READY -> "Verified local model " + modelRuntimeState.activeModelId + " is loaded in the native inference backend."
                        ModelRuntimePhase.GENERATING -> "Local inference is actively generating output."
                        ModelRuntimePhase.LOADING -> "The selected GGUF model is being verified and loaded."
                        ModelRuntimePhase.UNLOADING -> "The local model is releasing native resources."
                        ModelRuntimePhase.FAILED -> "The local model runtime failed (" + (modelRuntimeState.lastErrorCode ?: "unknown error") + ")."
                        ModelRuntimePhase.IDLE -> "No local model is loaded. Importing a GGUF file does not mean inference is ready."
                    }
                ),
                VitalLight(
                    id = "network",
                    title = "Device network",
                    state = when {
                        deviceSnapshot == null -> VitalLightState.UNKNOWN
                        deviceSnapshot!!.validatedInternet -> VitalLightState.HEALTHY
                        deviceSnapshot!!.networkTransport.isEmpty() -> VitalLightState.OFFLINE
                        else -> VitalLightState.DEGRADED
                    },
                    detail = when {
                        deviceSnapshot == null -> "Android network telemetry has not been captured yet."
                        deviceSnapshot!!.validatedInternet -> "Android reports validated internet access. Exchange endpoint health is checked separately."
                        deviceSnapshot!!.networkTransport.isEmpty() -> "Android reports no active network transport."
                        else -> "A network transport exists, but Android has not validated internet access."
                    }
                )
            ),
            modifier = Modifier.fillMaxWidth()
        )
        MarketWatchlistCard(snapshot = marketSnapshot, modifier = Modifier.fillMaxWidth())

        AIAdvisoryCard(
            summary = signalText,
            warning = "Rule-based strategy confluence only. Not a probability, guarantee, or order instruction.",
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Quant engine")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("RSI · 14", indicatorValue(validatedMarket, "RSI_14"), "Wilder momentum", Modifier.weight(1f))
            MetricCard("ADX · 14", indicatorValue(validatedMarket, "ADX_14"), "Trend strength", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                "MACD histogram",
                validatedMarket?.macdHistogram?.takeIf { it.isFinite() }?.let { "%.4f".format(java.util.Locale.US, it) } ?: "—",
                "12 / 26 / 9",
                Modifier.weight(1f)
            )
            MetricCard("VWAP", indicatorValue(validatedMarket, "VWAP"), "Volume weighted", Modifier.weight(1f))
        }

        SectionHeader("System overview")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                "Market feed",
                if (ready) "History ready" else "Unavailable",
                primaryMarket?.let { it.status.name } ?: "No verified snapshot",
                Modifier.weight(1f)
            )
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
