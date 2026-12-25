package com.aitradx.app.ui.components
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
@Composable fun DataFreshnessLabel(ageLabel:String,isStale:Boolean){ Text(if(isStale) "Stale · $ageLabel" else "Updated · $ageLabel",style=MaterialTheme.typography.labelSmall,color=if(isStale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
