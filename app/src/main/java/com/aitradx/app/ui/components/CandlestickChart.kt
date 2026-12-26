package com.aitradx.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aitradx.market.Candle
import com.aitradx.market.CandleValidator

@Composable
fun CandlestickChart(candles: List<Candle>, modifier: Modifier = Modifier) {
    when {
        candles.isEmpty() -> EmptyState(
            "No chart data",
            "Validated market candles will appear here.",
            modifier.fillMaxWidth().height(220.dp)
        )
        candles.any { CandleValidator.validate(it).isNotEmpty() } -> ErrorState(
            "Invalid chart data",
            "The candle series failed validation and was not drawn.",
            modifier.fillMaxWidth().height(220.dp)
        )
        else -> Canvas(modifier.fillMaxWidth().height(220.dp)) {
            val minPrice = candles.minOf { it.low }
            val maxPrice = candles.maxOf { it.high }
            val range = (maxPrice - minPrice).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val slot = size.width / candles.size
            val body = (slot * 0.58f).coerceAtLeast(1f)

            repeat(4) { index ->
                val y = size.height * index / 3f
                drawLine(
                    Color.Gray.copy(alpha = 0.22f),
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            candles.forEachIndexed { index, candle ->
                val x = slot * index + slot / 2f
                fun y(price: Double) = size.height -
                    (((price - minPrice) / range) * size.height).toFloat()
                val color = if (candle.close >= candle.open) Color(0xFFB9FF35) else Color(0xFFE05D68)
                drawLine(color, Offset(x, y(candle.high)), Offset(x, y(candle.low)), strokeWidth = 1.5f)
                val top = minOf(y(candle.open), y(candle.close))
                val bottom = maxOf(y(candle.open), y(candle.close))
                drawRect(
                    color,
                    topLeft = Offset(x - body / 2f, top),
                    size = androidx.compose.ui.geometry.Size(body, (bottom - top).coerceAtLeast(2f))
                )
            }
        }
    }
}
