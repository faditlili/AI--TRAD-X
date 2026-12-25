package com.aitradx.quant

import com.aitradx.market.Candle

data class VolumeNode(val priceLevel: Double, val volume: Double)

object VolumeProfile {
    fun calculate(candles: List<Candle>, buckets: Int): List<VolumeNode> {
        require(buckets > 0)
        val closed = candles.filter { it.isClosed }
        if (closed.isEmpty()) return emptyList()

        val low = closed.minOf { it.low }
        val high = closed.maxOf { it.high }
        if (high == low) return listOf(VolumeNode(low, closed.sumOf { it.volume }))

        val width = (high - low) / buckets
        val volumes = DoubleArray(buckets)
        closed.forEach { candle ->
            val index = (((candle.high + candle.low + candle.close) / 3.0 - low) / width)
                .toInt()
                .coerceIn(0, buckets - 1)
            volumes[index] += candle.volume
        }

        return volumes.indices.mapNotNull { index ->
            val volume = volumes[index]
            if (volume > 0.0) VolumeNode(low + (index + 0.5) * width, volume) else null
        }
    }
}
