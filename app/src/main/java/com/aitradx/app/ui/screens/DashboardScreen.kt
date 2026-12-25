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
import com.aitradx.app.ui.components.RiskStatusCard
import com.aitradx.app.ui.components.SectionHeader
@Composable fun DashboardScreen(){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text("AI-TRAD-X",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
  Text("Quantitative intelligence · On-device",color=MaterialTheme.colorScheme.onSurfaceVariant)
  RiskStatusCard("PROTECTION STATUS","Live trading remains disabled. AI cannot execute orders.",false,Modifier.fillMaxWidth())
  SectionHeader("System overview")
  Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
   MetricCard("Market feeds","Offline","No provider connected",Modifier.weight(1f))
   MetricCard("Local models","0 loaded","GGUF / MLC",Modifier.weight(1f))
  }
  DeviceHealthCard("Awaiting snapshot","Monitoring enabled","Not connected",modifier=Modifier.fillMaxWidth())
  Text("Safety mode is active until market data, storage and security validation are complete.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
