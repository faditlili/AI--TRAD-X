package com.aitradx.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.PaperPortfolioRepository
import com.aitradx.app.data.local.PaperOrderEntity
import com.aitradx.app.ui.components.EmptyState
import com.aitradx.app.ui.components.GlassCard
import com.aitradx.app.ui.components.LoadingState
import com.aitradx.app.ui.components.RiskStatusCard
import com.aitradx.app.ui.components.SectionHeader
import kotlinx.coroutines.delay
import java.util.Locale

private const val PAPER_LEDGER_REFRESH_MILLIS = 15_000L

@Composable
fun PortfolioScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember(context) {
        PaperPortfolioRepository(context.applicationContext as AiTradXApplication)
    }
    val orders by produceState<List<PaperOrderEntity>?>(null, repository, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = runCatching { repository.openOrders() }.getOrNull()
                delay(PAPER_LEDGER_REFRESH_MILLIS)
            }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Portfolio", style = MaterialTheme.typography.headlineLarge)
        RiskStatusCard(
            "PAPER-ONLY PROTECTION",
            "Live execution is disabled. Risk approval cannot be bypassed by AI or strategy signals.",
            false,
            Modifier.fillMaxWidth()
        )

        SectionHeader("Persisted paper orders")
        when {
            orders == null -> LoadingState("Opening encrypted paper ledger", Modifier.fillMaxWidth())
            orders!!.isEmpty() -> EmptyState(
                "No open paper orders",
                "The encrypted ledger is available, but there are no persisted open orders yet.",
                Modifier.fillMaxWidth()
            )
            else -> {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Open orders: " + orders!!.size, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Read from the local encrypted database · no live orders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                orders!!.forEach { order -> PaperOrderCard(order) }
            }
        }
    }
}

@Composable
private fun PaperOrderCard(order: PaperOrderEntity) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(order.symbol, style = MaterialTheme.typography.titleMedium)
                Text(
                    order.side + " · " + order.state,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (order.state == "REJECTED") MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "Quantity · " + if (order.quantity.isFinite()) "%.8f".format(Locale.US, order.quantity) else "Invalid",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Limit · " + (order.limitPrice?.takeIf { it.isFinite() && it > 0.0 }
                    ?.let { "%.8f".format(Locale.US, it) } ?: "Market / not set"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
