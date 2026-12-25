package org.umn.tanipadu.data.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.umn.tanipadu.data.SampleData
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.Locale

data class DetectedLocation(
    val desa: String,
    val lat: Double,
    val lng: Double,
    val gpsLat: Double,
    val gpsLng: Double,
    val alamat: String? = null,
)

internal class DeviceLocation(private val context: Context) {
    suspend fun detect(): DetectedLocation? {
        val location = fix() ?: return null
        val result = FloatArray(1)
        val (desa, lat, lng) = SampleData.wilayahDesa.minBy { (_, lat, lng) ->
            Location.distanceBetween(location.latitude, location.longitude, lat, lng, result)
            result[0]
        }
        return DetectedLocation(desa, lat, lng, location.latitude, location.longitude, street(location.latitude, location.longitude))
    }

    suspend fun position(): Pair<Double, Double>? = fix()?.let { it.latitude to it.longitude }

    @SuppressLint("MissingPermission")
    private suspend fun fix(): Location? {
        val fine = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!fine && !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        val priority = if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val location = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val token = CancellationTokenSource()
                continuation.invokeOnCancellation { token.cancel() }
                LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(priority, token.token)
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                    .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
                    .addOnCanceledListener { if (continuation.isActive) continuation.resume(null) }
            }
        }
        return location
    }

    @Suppress("DEPRECATION")
    private suspend fun street(lat: Double, lng: Double): String? = withTimeoutOrNull(8_000) {
        withContext(Dispatchers.IO) {
            runCatching {
                if (!Geocoder.isPresent()) return@runCatching null
                val address = Geocoder(context, Locale.forLanguageTag("id-ID")).getFromLocation(lat, lng, 1)?.firstOrNull()
                    ?: return@runCatching null
                val road = address.thoroughfare?.takeIf { it.isNotBlank() && it != "Unnamed Road" }
                val number = address.subThoroughfare?.takeIf { it.isNotBlank() }
                when {
                    road != null -> if (number != null) "$road No. $number" else road
                    else -> address.getAddressLine(0)?.split(",")?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() && !it.contains("+") }
                }
            }.getOrNull()
        }
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
