package com.aitradx.app.ui.components
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable fun InstrumentCard(symbol:String,price:String,change:String,detail:String="Market instrument",modifier:Modifier=Modifier){
 Card(modifier=modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)){ Row(Modifier.padding(16.dp)){
  Column(Modifier.weight(1f)){ Text(symbol,style=MaterialTheme.typography.titleMedium); Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
  Column { Text(price,style=MaterialTheme.typography.titleMedium); Text(change,style=MaterialTheme.typography.labelMedium,color=if(change.startsWith("-")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
 } }
}
