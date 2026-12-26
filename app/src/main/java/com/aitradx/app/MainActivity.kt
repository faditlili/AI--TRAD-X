package com.aitradx.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.aitradx.app.ui.screens.AiStudioScreen
import com.aitradx.app.ui.screens.DashboardScreen
import com.aitradx.app.ui.screens.MarketsScreen
import com.aitradx.app.ui.screens.PortfolioScreen
import com.aitradx.app.ui.screens.SettingsScreen

private enum class AppTab { DASHBOARD, MARKETS, PORTFOLIO, AI, SETTINGS }

private val Lime = Color(0xFFB9FF35)
private val DeepBackground = Color(0xFF070B09)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        setContent { AiTradXTheme { MainNavigation() } }
    }
}

@Composable
private fun AiTradXTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Lime,
        onPrimary = Color(0xFF172300),
        primaryContainer = Color(0xFF263A0D),
        onPrimaryContainer = Color(0xFFE5FFC0),
        secondary = Color(0xFF78E8BD),
        onSecondary = Color(0xFF06271B),
        background = DeepBackground,
        onBackground = Color(0xFFF1F5EA),
        surface = Color(0xE6121A15),
        onSurface = Color(0xFFF1F5EA),
        surfaceVariant = Color(0xFF1A251D),
        onSurfaceVariant = Color(0xFFB2BDAE),
        outline = Color(0xFF526447),
        outlineVariant = Color(0xFF34432E),
        error = Color(0xFFFF7777),
        onError = Color(0xFF3D0808)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun MainNavigation() {
    var selected by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF101A12),
                        DeepBackground,
                        Color(0xFF090F0D)
                    )
                )
            )
    ) {
        NavigationSuiteScaffold(
            containerColor = Color.Transparent,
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
                AppTab.MARKETS -> MarketsScreen()
                AppTab.PORTFOLIO -> PortfolioScreen()
                AppTab.AI -> AiStudioScreen()
                AppTab.SETTINGS -> SettingsScreen()
            }
        }
    }
}
