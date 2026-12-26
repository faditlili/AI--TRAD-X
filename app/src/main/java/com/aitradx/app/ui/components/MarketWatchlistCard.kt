package com.aitradx.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aitradx.app.data.MarketWatchlistSnapshot
import com.aitradx.strategy.AnalysisDataStatus
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Live watchlist view backed exclusively by the repository's validated snapshots.
 * Missing, stale, or rejected values remain explicitly unavailable.
 */
@Composable
fun MarketWatchlistCard(
    snapshot: MarketWatchlistSnapshot?,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "WATCHLIST INTELLIGENCE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    snapshot?.let { "${it.instruments.count { item -> item.analysis?.status == AnalysisDataStatus.READY }}/${it.instruments.size} VERIFIED" }
                        ?: "WAITING",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (snapshot != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BreadthMetric("ADV", snapshot.advancingCount, MaterialTheme.colorScheme.primary)
                    BreadthMetric("DECL", snapshot.decliningCount, MaterialTheme.colorScheme.error)
                    BreadthMetric("FLAT", snapshot.unchangedCount, MaterialTheme.colorScheme.onSurfaceVariant)
                    BreadthMetric(
                        "BREADTH",
                        snapshot.breadthPercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—",
                        MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    "${snapshot.validMoveCount}/${snapshot.instruments.size} valid one-minute moves · ${snapshot.breadthLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (snapshot == null) {
                Text(
                    "Waiting for exchange-verified market snapshots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                snapshot.instruments.forEachIndexed { index, instrument ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                    val analysis = instrument.analysis
                    val ready = analysis?.status == AnalysisDataStatus.READY
                    val change = instrument.oneMinuteChangePercent?.takeIf { ready }
                    val changeColor = when {
                        change == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        change > 0.0 -> MaterialTheme.colorScheme.primary
                        change < 0.0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                instrument.symbol,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (ready) analysis?.regime?.regime?.name?.replace('_', ' ') ?: "REGIME UNAVAILABLE"
                                else analysis?.status?.name?.replace('_', ' ') ?: instrument.errorCode ?: "NO SNAPSHOT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text(
                                instrument.lastPrice?.takeIf { ready }?.let { priceFormat.format(it) } ?: "—",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                change?.takeIf { ready }?.let { String.format(Locale.US, "%+.2f%% · 1m", it) } ?: "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = changeColor
                            )
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            val direction = analysis?.confluence?.direction
                                ?.takeIf { ready && it != com.aitradx.strategy.Direction.NEUTRAL }
                                ?.name?.replace('_', ' ')
                            Text(
                                direction ?: "NO CONSENSUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (ready) "VERIFIED" else "NOT READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    "Prices and one-minute moves are shown only when the corresponding analysis snapshot is valid.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val priceFormat = DecimalFormat("#,##0.########", DecimalFormatSymbols.getInstance(Locale.US))

@Composable
private fun BreadthMetric(label: String, value: Any, color: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}
