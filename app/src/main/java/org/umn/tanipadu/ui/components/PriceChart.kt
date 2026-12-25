package org.umn.tanipadu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.forecast.ForecastPoint
import org.umn.tanipadu.data.hasSameBasis
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import org.umn.tanipadu.util.pendek
import org.umn.tanipadu.util.rupiah
import java.time.LocalDate
import kotlin.math.sqrt

@Composable
fun PriceChart(
    history: List<PricePoint>,
    forecast: ForecastPoint?,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val measurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val harvest = TaniTheme.colors.harvest
    val forecastStyle = MaterialTheme.typography.labelSmall.copy(color = harvest.onContainer)
    val tagStyle = MaterialTheme.typography.labelMedium.angka().copy(color = MaterialTheme.colorScheme.onPrimary)
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surface
    val progress = remember(history, forecast) { Animatable(0f) }
    LaunchedEffect(history, forecast) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }

    Canvas(modifier.fillMaxWidth().height(height)) {
        if (history.isEmpty()) return@Canvas
        val values = history.map { it.harga } + listOfNotNull(forecast?.price)
        val rawMin = values.min()
        val rawMax = values.max()
        val pad = ((rawMax - rawMin) * 0.25f).toInt().coerceAtLeast(200)
        val min = (rawMin - pad).coerceAtLeast(0)
        val max = rawMax + pad
        val range = (max - min).toFloat()

        val chartLeft = 4.dp.toPx()
        val chartRight = size.width - 8.dp.toPx()
        val chartTop = 34.dp.toPx()
        val chartBottom = size.height - 24.dp.toPx()
        val firstDate = history.first().tanggal
        val lastObserved = history.last().tanggal
        val lastDate = forecast?.date ?: lastObserved
        val totalDays = (lastDate.toEpochDay() - firstDate.toEpochDay()).coerceAtLeast(1).toFloat()

        fun y(v: Int) = chartBottom - (v - min) / range * (chartBottom - chartTop)
        fun x(date: LocalDate) = chartLeft + (date.toEpochDay() - firstDate.toEpochDay()).toFloat() / totalDays * (chartRight - chartLeft)
        fun at(p: PricePoint) = Offset(x(p.tanggal), y(p.harga))

        val segments = mutableListOf(mutableListOf(history.first()))
        history.zipWithNext().forEach { (a, b) ->
            if (a.hasSameBasis(b)) segments.last().add(b) else segments.add(mutableListOf(b))
        }

        drawLine(baseline, Offset(chartLeft, chartBottom), Offset(chartRight, chartBottom), 1.dp.toPx())

        val reveal = chartLeft + (size.width - chartLeft) * progress.value
        clipRect(right = reveal) {
            segments.forEach { seg ->
                if (seg.size < 2) return@forEach
                val line = smoothPath(seg.map { at(it) })
                val area = Path().apply {
                    addPath(line)
                    lineTo(at(seg.last()).x, chartBottom)
                    lineTo(at(seg.first()).x, chartBottom)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0f)), startY = chartTop, endY = chartBottom))
                drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            if (forecast != null) {
                val start = at(history.last())
                val end = Offset(x(forecast.date), y(forecast.price))
                drawLine(harvest.main, start, end, 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f)))
                drawCircle(surface, 5.dp.toPx(), end)
                drawCircle(harvest.main, 5.dp.toPx(), end, style = Stroke(2.dp.toPx()))
            }
        }

        if (progress.value > 0.98f) {
            val now = at(history.last())
            drawCircle(surface, 7.dp.toPx(), now)
            drawCircle(color, 5.dp.toPx(), now)
            val tag = measurer.measure(history.last().harga.rupiah(), tagStyle)
            val tw = tag.size.width + 16.dp.toPx()
            val th = tag.size.height + 8.dp.toPx()
            val tx = (now.x - tw / 2).coerceIn(0f, size.width - tw)
            val ty = (now.y - th - 10.dp.toPx()).coerceAtLeast(0f)
            drawRoundRect(color, Offset(tx, ty), Size(tw, th), CornerRadius(th / 2, th / 2))
            drawText(tag, topLeft = Offset(tx + 8.dp.toPx(), ty + 4.dp.toPx()))
        }

        val labelTop = chartBottom + 6.dp.toPx()
        drawText(measurer.measure(firstDate.pendek(), axisStyle), topLeft = Offset(chartLeft, labelTop))
        if (forecast != null) {
            val today = measurer.measure("Hari ini", axisStyle)
            val todayX = (x(lastObserved) - today.size.width / 2f).coerceIn(chartLeft, chartRight - today.size.width)
            drawText(today, topLeft = Offset(todayX, labelTop))
            val end = measurer.measure(forecast.date.pendek(), forecastStyle)
            drawText(end, topLeft = Offset(chartRight - end.size.width, labelTop))
        } else if (lastObserved != firstDate) {
            val end = measurer.measure(lastObserved.pendek(), axisStyle)
            drawText(end, topLeft = Offset(chartRight - end.size.width, labelTop))
        }
    }
}

private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    val n = points.size
    if (n == 1) return path
    val dx = FloatArray(n - 1) { points[it + 1].x - points[it].x }
    val slope = FloatArray(n - 1) { if (dx[it] == 0f) 0f else (points[it + 1].y - points[it].y) / dx[it] }
    val tangent = FloatArray(n)
    tangent[0] = slope[0]
    tangent[n - 1] = slope[n - 2]
    for (i in 1 until n - 1) {
        tangent[i] = if (slope[i - 1] * slope[i] <= 0f) 0f else (slope[i - 1] + slope[i]) / 2f
    }
    for (i in 0 until n - 1) {
        if (slope[i] == 0f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val a = tangent[i] / slope[i]
            val b = tangent[i + 1] / slope[i]
            val h = a * a + b * b
            if (h > 9f) {
                val t = 3f / sqrt(h)
                tangent[i] = t * a * slope[i]
                tangent[i + 1] = t * b * slope[i]
            }
        }
    }
    for (i in 0 until n - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val d = dx[i] / 3f
        path.cubicTo(p0.x + d, p0.y + tangent[i] * d, p1.x - d, p1.y - tangent[i + 1] * d, p1.x, p1.y)
    }
    return path
}
