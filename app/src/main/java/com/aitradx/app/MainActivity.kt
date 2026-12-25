package com.aitradx.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class AppTab { DASHBOARD, MARKETS, PORTFOLIO, AI, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AiTradXTheme { MainNavigation() } }
    }
}

@Composable
private fun AiTradXTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun MainNavigation() {
    var selected by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    NavigationSuiteScaffold(
        navigationSuiteType = NavigationSuiteType.NavigationBar,
        navigationSuiteItems = {
            item(
                icon = { androidx.compose.material3.Icon(Icons.Outlined.Home, contentDescription = null) },
                label = { Text("Home") },
                selected = selected == AppTab.DASHBOARD,
                onClick = { selected = AppTab.DASHBOARD }
            )
            item(
                icon = { androidx.compose.material3.Icon(Icons.Outlined.ShowChart, contentDescription = null) },
                label = { Text("Markets") },
                selected = selected == AppTab.MARKETS,
                onClick = { selected = AppTab.MARKETS }
            )
            item(
                icon = { androidx.compose.material3.Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null) },
                label = { Text("Portfolio") },
                selected = selected == AppTab.PORTFOLIO,
                onClick = { selected = AppTab.PORTFOLIO }
            )
            item(
                icon = { androidx.compose.material3.Icon(Icons.Outlined.Psychology, contentDescription = null) },
                label = { Text("AI Studio") },
                selected = selected == AppTab.AI,
                onClick = { selected = AppTab.AI }
            )
            item(
                icon = { androidx.compose.material3.Icon(Icons.Outlined.Tune, contentDescription = null) },
                label = { Text("Settings") },
                selected = selected == AppTab.SETTINGS,
                onClick = { selected = AppTab.SETTINGS }
            )
        }
    ) {
        when (selected) {
            AppTab.DASHBOARD -> DashboardScreen()
            AppTab.MARKETS -> SectionScreen("Markets", "Watchlists, live market feeds and verified candle history.")
            AppTab.PORTFOLIO -> SectionScreen("Portfolio", "Paper positions, exposure, accounting and risk overview.")
            AppTab.AI -> SectionScreen("AI Studio", "Local model lifecycle, provider health and advisory-only analysis.")
            AppTab.SETTINGS -> SectionScreen("Settings & Security", "Device integration, privacy, vault and application controls.")
        }
    }
}

@Composable
private fun DashboardScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(Modifier.height(22.dp))
                Text("AI-TRAD-X", fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("Quantitative intelligence · On-device", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("PROTECTION STATUS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.height(8.dp))
                        Text("Safe mode", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Live trading is disabled. AI is advisory-only.", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            item { StatusRow("Market data", "Not connected") }
            item { StatusRow("Local AI models", "Not loaded") }
            item { StatusRow("Risk engine", "Fail-closed · Disabled") }
            item { StatusRow("Device runtime", "Monitoring adapter ready") }
            item { StatusRow("Encrypted vault", "Not configured") }
            item {
                Text(
                    "Connect data sources and complete security setup before enabling operational workflows.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionScreen(title: String, description: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Foundation module · implementation in progress", modifier = Modifier.padding(20.dp))
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}
