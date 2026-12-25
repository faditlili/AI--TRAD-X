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
import com.aitradx.app.ui.components.DeviceHealthCard
import com.aitradx.app.ui.components.SecurityStatusCard
@Composable fun SettingsScreen(){
 Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text("Settings & security",style=MaterialTheme.typography.headlineLarge)
  SecurityStatusCard("Not configured","Strong biometric required",Modifier.fillMaxWidth())
  DeviceHealthCard("Not measured","Thermal-aware scheduling","Validated network required",Modifier.fillMaxWidth())
  Text("Permissions are requested only when a feature needs them. No exchange credentials are required for market-data-only mode.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
