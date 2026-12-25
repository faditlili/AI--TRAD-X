package com.aitradx.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import com.aitradx.app.ui.screens.AiStudioScreen
import com.aitradx.app.ui.screens.DashboardScreen
import com.aitradx.app.ui.screens.MarketsScreen
import com.aitradx.app.ui.screens.PortfolioScreen
import com.aitradx.app.ui.screens.SettingsScreen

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
