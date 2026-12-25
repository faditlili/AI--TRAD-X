package com.aitradx.app.ui.components
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aitradx.market.Candle
@Composable fun CandlestickChart(candles:List<Candle>,modifier:Modifier=Modifier){
 Canvas(modifier.fillMaxWidth().height(220.dp)){
  if(candles.isEmpty()) return@Canvas
  val min=candles.minOf{it.low}; val max=candles.maxOf{it.high}; val range=(max-min).takeIf{it>0}?:1.0
  val slot=size.width/candles.size; val body=(slot*0.58f).coerceAtLeast(1f)
  repeat(4){i-> val y=size.height*i/3f; drawLine(androidx.compose.ui.graphics.Color.Gray.copy(alpha=.22f),Offset(0f,y),Offset(size.width,y),strokeWidth=1f) }
  candles.forEachIndexed { i,c ->
   val x=slot*i+slot/2f
   fun y(price:Double)=size.height-(((price-min)/range)*size.height).toFloat()
   val rising=c.close>=c.open
   val color=if(rising) androidx.compose.ui.graphics.Color(0xFF20B486) else androidx.compose.ui.graphics.Color(0xFFE05D68)
   drawLine(color,Offset(x,y(c.high)),Offset(x,y(c.low)),strokeWidth=1.5f)
   val top=minOf(y(c.open),y(c.close)); val bottom=maxOf(y(c.open),y(c.close))
   drawRect(color,topLeft=Offset(x-body/2,top),size=androidx.compose.ui.geometry.Size(body,(bottom-top).coerceAtLeast(2f)))
  }
 }
}
