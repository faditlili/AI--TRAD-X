package com.aitradx.quant
import com.aitradx.market.Candle
data class VolumeNode(val priceLevel:Double,val volume:Double)
object VolumeProfile {
 fun calculate(candles:List<Candle>,buckets:Int):List<VolumeNode> {
  require(buckets>0)
  val closed=candles.filter{it.isClosed}; if(closed.isEmpty()) return emptyList()
  val low=closed.minOf{it.low}; val high=closed.maxOf{it.high}
  if(high==low) return listOf(VolumeNode(low,closed.sumOf{it.volume}))
  val width=(high-low)/buckets
  val volumes=DoubleArray(buckets)
  closed.forEach { c ->
   val index=(((c.high+c.low+c.close)/3-low)/width).toInt().coerceIn(0,buckets-1)
   volumes[index]+=c.volume
  }
  return volumes.mapIndexedNotNull{i,v->if(v>0) VolumeNode(low+(i+0.5)*width,v) else null}
 }
}
