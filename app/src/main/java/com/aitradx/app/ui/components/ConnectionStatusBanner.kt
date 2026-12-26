package com.aitradx.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ConnectionStatusBanner(label: String, connected: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val accent = if (connected) Color(0xFFB9FF35) else MaterialTheme.colorScheme.error
    Surface(
        modifier = modifier.border(BorderStroke(1.dp, accent.copy(alpha = 0.42f)), shape),
        shape = shape,
        color = accent.copy(alpha = 0.10f)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(
                if (connected) "● Connected · $label" else "● Offline · $label",
                color = if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
