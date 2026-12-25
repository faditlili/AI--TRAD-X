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
import com.aitradx.app.ui.components.AIAdvisoryCard
import com.aitradx.app.ui.components.EmptyState
import com.aitradx.app.ui.components.ModelStatusCard
@Composable fun AiStudioScreen(){
 Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Text("AI Studio",style=MaterialTheme.typography.headlineLarge)
  ModelStatusCard("No model selected","Not loaded","GGUF / MLC",Modifier.fillMaxWidth())
  AIAdvisoryCard("No analysis available yet.","Model output is advisory-only and never authorizes an order.",Modifier.fillMaxWidth())
  EmptyState("Model library is empty","Import and verify a compatible local model to continue.",Modifier.fillMaxWidth())
 }
}
