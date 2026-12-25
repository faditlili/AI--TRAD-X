package com.aitradx.app.ui.components
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable fun ErrorState(title:String,detail:String,modifier:Modifier=Modifier){
 Column(modifier.padding(16.dp)){ Text(title,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.error); Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
}
