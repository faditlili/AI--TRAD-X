package com.aitradx.app.ui.screens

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.MetricCard
import com.aitradx.app.ui.components.ProVitalIndicatorsCard
import com.aitradx.app.ui.components.RiskStatusCard
import com.aitradx.app.ui.components.SectionHeader

@Composable
fun DashboardScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("AI-TRAD-X", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Quantitative intelligence · On-device", color = MaterialTheme.colorScheme.onSurfaceVariant)

        RiskStatusCard(
            "PROTECTION STATUS",
            "Paper-first safety is active. Live order execution is disabled.",
            false,
            Modifier.fillMaxWidth()
        )

        SectionHeader("PRO market pulse")
        ProVitalIndicatorsCard(
            regime = null,
            breadth = null,
            volatility = null,
            coverage = null,
            dataStatus = "NO VERIFIED FEED",
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("System overview")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("Market feeds", "Offline", "No provider snapshot", Modifier.weight(1f))
            MetricCard("Local models", "0 loaded", "GGUF / MLC runtime", Modifier.weight(1f))
        }

        SectionHeader("Device status")
        DeviceHealthCard(
            memory = "Awaiting snapshot",
            thermal = "Monitoring enabled",
            network = "Not connected",
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Safety boundary")
        Text(
            "Indicators become available only after validated market data and connected runtime services are wired into the dashboard. Missing data is never replaced with sample values.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
