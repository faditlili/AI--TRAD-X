package com.aitradx.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Compact PRO-style market pulse. Values are deliberately supplied by the caller:
 * this component never fabricates market readings or treats missing data as zero.
 */
@Composable
fun ProVitalIndicatorsCard(
    regime: String?,
    breadth: String?,
    volatility: String?,
    coverage: String?,
    dataStatus: String,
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
                    "MARKET PULSE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    dataStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    "Market regime",
                    regime ?: "—",
                    if (regime == null) "Awaiting validated candles" else "Derived from closed candles",
                    Modifier.weight(1f)
                )
                MetricCard(
                    "Market breadth",
                    breadth ?: "—",
                    if (breadth == null) "Awaiting ticker snapshot" else "Advancers / valid symbols",
                    Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    "Volatility",
                    volatility ?: "—",
                    if (volatility == null) "Not yet calculated" else "ATR / realized volatility",
                    Modifier.weight(1f)
                )
                MetricCard(
                    "Feed coverage",
                    coverage ?: "—",
                    if (coverage == null) "No verified scan cycle" else "Successfully analyzed universe",
                    Modifier.weight(1f)
                )
            }
            Text(
                "Unavailable readings stay blank; stale or incomplete feeds must never be presented as live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
