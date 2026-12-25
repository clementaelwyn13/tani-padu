package org.umn.tanipadu.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.umn.tanipadu.data.PricePoint
import org.umn.tanipadu.data.PriceSource
import org.umn.tanipadu.data.PriceSummary
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.angka
import org.umn.tanipadu.util.pendek
import org.umn.tanipadu.util.persen
import org.umn.tanipadu.util.rupiah

private fun PricePoint.sumberPendek(): String = when (sumber) {
    PriceSource.DATA_AWAL -> "Data contoh"
    PriceSource.PIHPS -> "PIHPS BI"
    PriceSource.PRODUSEN, PriceSource.KONSUMEN -> "Bapanas"
    PriceSource.INFO_PANGAN -> "Info Pangan Jakarta"
}

@Composable
fun PriceSourceCaption(summary: PriceSummary, modifier: Modifier = Modifier, detail: Boolean = false) {
    val point = summary.terbaru
    val text = when {
        point.sumber == PriceSource.DATA_AWAL -> "Data contoh"
        !detail -> "${point.sumberPendek()} · ${point.tanggal.pendek()}"
        else -> buildString {
            append(point.sumberPendek())
            append(if (point.sumber == PriceSource.PRODUSEN) " · harga produsen" else " · perkiraan harga petani")
            if (point.butirPerKg > 1) append(" · ±${point.butirPerKg} butir/kg")
            append(" · ${point.tanggal.pendek()}")
        }
    }
    PriceNote(text, modifier)
}

@Composable
fun PriceNote(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun PriceWeekTrend(summary: PriceSummary, modifier: Modifier = Modifier) {
    if (summary.terbaru.sumber == PriceSource.DATA_AWAL) return
    summary.perubahanPersen?.let { change ->
        val trend = when {
            change > 0 -> "Naik ${change.persen()}"
            change < 0 -> "Turun ${change.persen()}"
            else -> "Tetap"
        }
        TrendPill(change >= 0, trend, modifier)
    }
}

@Composable
fun PriceForecastCaption(summary: PriceSummary, horizon: Int, modifier: Modifier = Modifier) {
    val forecast = summary.forecast(horizon)
    if (forecast == null) {
        PriceNote("Belum bisa diperkirakan", modifier)
        return
    }
    Row(modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("Perkiraan ${forecast.date.pendek()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${forecast.price.rupiah()}/${summary.commodity.satuan}",
                style = MaterialTheme.typography.titleMedium.angka(),
                color = TaniTheme.colors.harvest.onContainer,
            )
        }
        Column {
            Text("Kisaran", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.align(androidx.compose.ui.Alignment.End))
            Text(
                "${forecast.lower.rupiah()} – ${forecast.upper.rupiah().removePrefix("Rp")}",
                style = MaterialTheme.typography.bodyMedium.angka(),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
fun PriceRangeBar(points: List<PricePoint>, today: Int, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return
    val low = points.minOf { it.harga }
    val high = points.maxOf { it.harga }
    val avg = points.sumOf { it.harga } / points.size
    val colors = TaniTheme.colors
    val diff = if (avg == 0) 0.0 else (today - avg) * 100.0 / avg
    val (verdict, tone) = when {
        high != low && today >= high -> "Tertinggi 30 hari" to colors.danger
        high != low && today <= low -> "Terendah 30 hari" to colors.success
        kotlin.math.abs(diff) < 1.0 -> "Sekitar rata-rata" to colors.info
        diff > 0 -> "${diff.persen()} di atas rata-rata" to colors.harvest
        else -> "${(-diff).persen()} di bawah rata-rata" to colors.success
    }
    val gradient = listOf(colors.success.main, colors.harvest.main, colors.danger.main).map { it.copy(alpha = 0.55f) }
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = MaterialTheme.colorScheme.surface
    val marker = tone.main
    val measurer = rememberTextMeasurer()
    val avgLabel = MaterialTheme.typography.labelSmall.copy(color = tick)
    fun pos(v: Int) = if (high == low) 0.5f else ((v - low).toFloat() / (high - low)).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                PriceNote("Hari ini")
                Text(today.rupiah(), style = MaterialTheme.typography.titleLarge.angka())
            }
            Pill(verdict, tone)
        }
        Canvas(Modifier.fillMaxWidth().padding(top = 18.dp).height(46.dp)) {
            val inset = 10.dp.toPx()
            val width = size.width - inset * 2
            val h = 10.dp.toPx()
            val cy = 12.dp.toPx()
            val r = CornerRadius(h / 2, h / 2)
            drawRoundRect(Brush.horizontalGradient(gradient, startX = inset, endX = inset + width), Offset(inset, cy - h / 2), Size(width, h), r)
            val ax = inset + width * pos(avg)
            drawLine(tick, Offset(ax, cy - h / 2 - 5.dp.toPx()), Offset(ax, cy + h / 2 + 5.dp.toPx()), 2.dp.toPx(), cap = StrokeCap.Round)
            val label = measurer.measure("Rata-rata ${avg.rupiah()}", avgLabel)
            val lx = (ax - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
            drawText(label, topLeft = Offset(lx, cy + h / 2 + 8.dp.toPx()))
            val mx = inset + width * pos(today)
            drawCircle(ring, 11.dp.toPx(), Offset(mx, cy))
            drawCircle(marker, 8.dp.toPx(), Offset(mx, cy))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Column(Modifier.weight(1f)) {
                PriceNote("Terendah")
                Text(low.rupiah(), style = MaterialTheme.typography.labelLarge.angka())
            }
            Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.End) {
                PriceNote("Tertinggi")
                Text(high.rupiah(), style = MaterialTheme.typography.labelLarge.angka())
            }
        }
    }
}

@Composable
fun AdilLabel(modifier: Modifier = Modifier, text: String = "Adil Price") {
    Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .padding(end = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(TaniTheme.colors.harvest.main),
        )
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
