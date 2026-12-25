package com.aitradx.app.ui.components
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable fun ConnectionStatusBanner(label:String,connected:Boolean,modifier:Modifier=Modifier){
 Surface(modifier=modifier,shape=RoundedCornerShape(14.dp),color=if(connected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer){
  Row(Modifier.padding(horizontal=14.dp,vertical=10.dp)){ Text(if(connected) "Connected · $label" else "Offline · $label",color=if(connected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,style=MaterialTheme.typography.labelLarge) }
 }
}
