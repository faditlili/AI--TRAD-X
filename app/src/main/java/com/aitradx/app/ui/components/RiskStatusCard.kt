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
@Composable fun RiskStatusCard(title:String,detail:String,enabled:Boolean,modifier:Modifier=Modifier){
 Card(modifier=modifier,shape=RoundedCornerShape(22.dp)){ Column(Modifier.padding(18.dp)){
  Text(title,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
  Text(if(enabled) "Protection active" else "Trading locked",style=MaterialTheme.typography.titleLarge)
  Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 } }
}
