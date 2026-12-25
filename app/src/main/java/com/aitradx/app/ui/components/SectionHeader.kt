package com.aitradx.app.ui.components
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
@Composable fun SectionHeader(title:String,modifier:Modifier=Modifier){ Text(title,modifier=modifier,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold) }
