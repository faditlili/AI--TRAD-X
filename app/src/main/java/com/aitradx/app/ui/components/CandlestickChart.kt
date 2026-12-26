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
import com.aitradx.market.CandleSeriesValidator
import com.aitradx.market.CandleInterval

@Composable
fun CandlestickChart(candles: List<Candle>, modifier: Modifier = Modifier) {
    when {
        candles.isEmpty() -> EmptyState(
            "No chart data",
            "Validated market candles will appear here.",
            modifier.fillMaxWidth().height(220.dp)
        )
        CandleSeriesValidator.validateClosedSeries(candles) != null -> ErrorState(
            "Invalid chart data",
            CandleSeriesValidator.validateClosedSeries(candles) ?: "The candle series is invalid.",
            modifier.fillMaxWidth().height(220.dp)
        )
        else -> Canvas(modifier.fillMaxWidth().height(220.dp)) {
            val minPrice = candles.minOf { it.low }
            val maxPrice = candles.maxOf { it.high }
            val range = (maxPrice - minPrice).takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            val firstTime = candles.first().openTime.toDouble()
            val lastTime = candles.last().closeTime.toDouble()
            val timeRange = (lastTime - firstTime).coerceAtLeast(1.0)
            val intervalMillis = CandleInterval.fromWire(candles.first().interval)!!.durationMillis
            val body = ((intervalMillis / timeRange) * size.width * 0.58)
                .toFloat().coerceIn(1f, 18f)

            repeat(4) { index ->
                val y = size.height * index / 3f
                drawLine(
                    Color.Gray.copy(alpha = 0.22f),
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            candles.forEach { candle ->
                val midpoint = candle.openTime + (candle.closeTime - candle.openTime) / 2.0
                val x = (((midpoint - firstTime) / timeRange) * size.width).toFloat()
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
