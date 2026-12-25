package com.aitradx.app.ui.components
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable fun DeviceHealthCard(memory:String,thermal:String,network:String,battery:String="Unknown",modifier:Modifier=Modifier){
 Card(modifier=modifier,shape=RoundedCornerShape(22.dp)){ Column(Modifier.padding(18.dp)){
  Text("DEVICE HEALTH",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
  Text("Memory · $memory",style=MaterialTheme.typography.bodyMedium)
  Text("Thermal · $thermal",style=MaterialTheme.typography.bodyMedium)
  Text("Battery · $battery",style=MaterialTheme.typography.bodyMedium)
  Text("Network · $network",style=MaterialTheme.typography.bodyMedium)
 } }
}
