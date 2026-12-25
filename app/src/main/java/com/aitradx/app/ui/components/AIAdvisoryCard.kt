package com.aitradx.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AIAdvisoryCard(summary: String, warning: String, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Column(Modifier.padding(18.dp)) {
            Text("AI ADVISORY · NOT AN EXECUTION SIGNAL", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
