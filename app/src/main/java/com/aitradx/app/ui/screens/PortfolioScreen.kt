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
import com.aitradx.app.ui.components.EmptyState
import com.aitradx.app.ui.components.PortfolioSummaryCard
import com.aitradx.app.ui.components.RiskStatusCard
@Composable fun PortfolioScreen(){
 Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text("Portfolio",style=MaterialTheme.typography.headlineLarge)
  PortfolioSummaryCard("—",0,"Paper mode",Modifier.fillMaxWidth())
  RiskStatusCard("Risk engine","All trade permissions remain locked by default.",false,Modifier.fillMaxWidth())
  EmptyState("No paper positions","Positions appear after a validated paper execution.",Modifier.fillMaxWidth())
 }
}
