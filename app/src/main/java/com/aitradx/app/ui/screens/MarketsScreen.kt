package com.aitradx.app.ui.screens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aitradx.app.ui.components.ConnectionStatusBanner
import com.aitradx.app.ui.components.EmptyState
import com.aitradx.app.ui.components.SectionHeader
@Composable fun MarketsScreen(){
 Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text("Markets",style=MaterialTheme.typography.headlineLarge)
  ConnectionStatusBanner("Market data",false,Modifier.fillMaxWidth())
  SectionHeader("Watchlist")
  EmptyState("No instruments yet","Add a market-data provider before showing prices or charts.",Modifier.fillMaxWidth())
 }
}
