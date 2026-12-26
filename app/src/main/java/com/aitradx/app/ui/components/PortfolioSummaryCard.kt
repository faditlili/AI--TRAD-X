package com.aitradx.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PortfolioSummaryCard(
    equity: String,
    openPositions: Int?,
    mode: String,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier) {
        Column(Modifier.padding(18.dp)) {
            Text("PAPER PORTFOLIO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(equity, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            val positionsLabel = openPositions?.let { "$it open positions" } ?: "Positions unavailable"
            Text("$positionsLabel · $mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
