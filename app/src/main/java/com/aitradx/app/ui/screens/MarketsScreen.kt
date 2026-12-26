package com.aitradx.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.MarketWatchlistRepository
import com.aitradx.app.data.MarketWatchlistSnapshot
import com.aitradx.app.ui.components.ConnectionStatusBanner
import com.aitradx.app.ui.components.EmptyState
import com.aitradx.app.ui.components.GlassCard
import com.aitradx.app.ui.components.InstrumentCard
import com.aitradx.app.ui.components.LoadingState
import com.aitradx.app.ui.components.SectionHeader
import kotlinx.coroutines.delay
import java.util.Locale

private const val WATCHLIST_REFRESH_MILLIS = 60_000L

@Composable
fun MarketsScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember(context) {
        MarketWatchlistRepository(context.applicationContext as AiTradXApplication)
    }
    val watchlist by produceState<MarketWatchlistSnapshot?>(
        initialValue = null, key1 = repository, key2 = lifecycleOwner
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = runCatching { repository.refresh() }.getOrNull()
                delay(WATCHLIST_REFRESH_MILLIS)
            }
        }
    }
    val connected = watchlist?.instruments?.any {
        it.analysis?.status == com.aitradx.strategy.AnalysisDataStatus.READY
    } == true

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Markets", style = MaterialTheme.typography.headlineLarge)
        ConnectionStatusBanner("Verified closed-candle feed", connected, Modifier.fillMaxWidth())

        SectionHeader("Market breadth · 1 minute")
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    watchlist?.breadthLabel ?: "Waiting for verified market history",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    watchlist?.let {
                        "${it.validMoveCount}/${it.instruments.size} instruments with verified movement · " +
                            (it.breadthPercent?.let { value -> "%.1f%% advancing".format(Locale.US, value) }
                                ?: "breadth unavailable")
                    } ?: "No synthetic or sample prices are displayed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader("Cross-asset risk · BTC benchmark")
        CrossAssetRiskCard(watchlist)

        SectionHeader("Watchlist")
        if (watchlist == null) {
            LoadingState("Synchronizing verified market history", Modifier.fillMaxWidth())
        } else if (watchlist!!.instruments.none { it.analysis != null }) {
            EmptyState(
                "Market feed unavailable",
                "The exchange could not provide validated closed candles. Previous data is not presented as live.",
                Modifier.fillMaxWidth()
            )
        } else {
            watchlist!!.instruments.forEach { instrument ->
                val price = instrument.lastPrice?.let { value ->
                    when {
                        value >= 1000.0 -> "%.2f".format(Locale.US, value)
                        value >= 1.0 -> "%.4f".format(Locale.US, value)
                        else -> "%.6f".format(Locale.US, value)
                    }
                } ?: "—"
                val change = instrument.oneMinuteChangePercent?.let { value ->
                    "%+.2f%% · 1m".format(Locale.US, value)
                } ?: (instrument.analysis?.status?.name ?: "Unavailable")
                val detail = instrument.analysis?.let {
                    "${it.status.name} · ${it.candleCount} closed candles"
                } ?: "Feed unavailable"
                InstrumentCard(
                    symbol = instrument.symbol,
                    price = price,
                    change = change,
                    detail = detail,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CrossAssetRiskCard(snapshot: MarketWatchlistSnapshot?) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val risk = snapshot?.crossAssetRisk
            if (risk == null) {
                Text(
                    "Risk matrix unavailable",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "At least three verified instruments and twenty aligned one-minute returns are required. Missing bars are not forward-filled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Benchmark: ${risk.benchmarkSymbol} · as of ${risk.asOfTimestamp}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                risk.symbols.forEach { symbol ->
                    val beta = risk.betaToBenchmark[symbol]
                    val volatility = risk.annualizedVolatility[symbol]
                    val correlation = risk.correlationMatrix[symbol]?.get(risk.benchmarkSymbol)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(symbol, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "β ${beta?.let { "%.2f".format(Locale.US, it) } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "ρ ${correlation?.let { "%.2f".format(Locale.US, it) } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Vol ${volatility?.let { "%.1f%%".format(Locale.US, it * 100.0) } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(
                    "Historical one-minute returns · annualized using 365×24×60 periods · coverage varies by pair.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
