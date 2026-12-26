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
 * Compact market-pulse panel. Values are supplied by a validated data snapshot;
 * missing values remain unavailable rather than being replaced with sample data.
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                VitalMetricCell(
                    "Market regime",
                    regime,
                    "Closed-candle analysis",
                    Modifier.weight(1f)
                )
                VitalMetricCell(
                    "Market breadth",
                    breadth,
                    "Advancers across valid symbols",
                    Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                VitalMetricCell(
                    "Volatility",
                    volatility,
                    "ATR / realized volatility",
                    Modifier.weight(1f)
                )
                VitalMetricCell(
                    "Feed coverage",
                    coverage,
                    "Verified scan coverage",
                    Modifier.weight(1f)
                )
            }
            Text(
                "Missing or stale data is never shown as live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VitalMetricCell(
    label: String,
    value: String?,
    detail: String,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value ?: "—", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(
            if (value == null) "Awaiting verified data" else detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
