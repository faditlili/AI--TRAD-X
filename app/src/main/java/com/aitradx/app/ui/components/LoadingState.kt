package com.aitradx.app.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
@Composable fun LoadingState(label:String,modifier:Modifier=Modifier){
 Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){ CircularProgressIndicator(); Text(label,style=MaterialTheme.typography.bodyMedium) }
}
