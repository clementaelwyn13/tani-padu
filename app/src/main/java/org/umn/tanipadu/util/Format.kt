package org.umn.tanipadu.util

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val indonesia: Locale = Locale.forLanguageTag("id-ID")
private val angka: NumberFormat = NumberFormat.getIntegerInstance(indonesia)

fun Int.angka(): String = angka.format(this)
fun Int.rupiah(): String = "Rp" + angka.format(this)
fun Long.rupiah(): String = "Rp" + angka.format(this)

fun Long.rupiahSingkat(): String = when {
    this >= 1_000_000_000 -> "Rp" + String.format(indonesia, "%.1f", this / 1_000_000_000.0).removeSuffix(",0") + " M"
    this >= 1_000_000 -> "Rp" + String.format(indonesia, "%.1f", this / 1_000_000.0).removeSuffix(",0") + " Jt"
    this >= 1_000 -> "Rp" + (this / 1_000) + " rb"
    else -> rupiah()
}

fun Double.persen(): String = String.format(indonesia, "%.1f", abs(this)) + "%"

fun Double.persenBertanda(): String = (if (this >= 0) "+" else "-") + persen()

private val tanggalPanjang = DateTimeFormatter.ofPattern("d MMMM yyyy", indonesia)
private val tanggalPendek = DateTimeFormatter.ofPattern("d MMM", indonesia)
private val tanggalSedang = DateTimeFormatter.ofPattern("d MMM yyyy", indonesia)

fun LocalDate.panjang(): String = format(tanggalPanjang)
fun LocalDate.pendek(): String = format(tanggalPendek).replace(".", "")
fun LocalDate.sedang(): String = format(tanggalSedang).replace(".", "")

fun jarakKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Int {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
    return (2 * r * asin(sqrt(a))).roundToInt().coerceAtLeast(1)
}

fun bukaWhatsApp(context: Context, nomor: String, pesan: String) {
    val uri = ("https://wa.me/$nomor?text=" + android.net.Uri.encode(pesan)).toUri()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: Exception) {
        Toast.makeText(context, "WhatsApp atau browser tidak ditemukan", Toast.LENGTH_SHORT).show()
    }
}

fun bukaPeta(context: Context, lat: Double, lng: Double, petunjukArah: Boolean = false) {
    val coordinates = "$lat,$lng"
    val url = if (petunjukArah) "https://www.google.com/maps/dir/?api=1&destination=$coordinates"
        else "https://www.google.com/maps/search/?api=1&query=$coordinates"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: Exception) {
        Toast.makeText(context, "Aplikasi peta atau browser tidak ditemukan", Toast.LENGTH_SHORT).show()
    }
}
