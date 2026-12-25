package org.umn.tanipadu.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import org.umn.tanipadu.BuildConfig
import org.umn.tanipadu.util.bukaPeta

data class MapPin(val id: String, val title: String, val lat: Double, val lng: Double, val color: Color? = null) {
    val position get() = LatLng(lat, lng)
}

@Composable
fun MapUnavailable(pin: MapPin?, message: String) {
    val context = LocalContext.current
    TaniCard(contentPadding = PaddingValues(16.dp)) {
        Text(message)
        if (pin != null) SoftButton("Buka lokasi di Maps", { bukaPeta(context, pin.lat, pin.lng) })
    }
}

@Composable
fun TaniMap(height: Dp, pins: List<MapPin>) {
    val context = LocalContext.current
    val mapsAvailable = remember(context) {
        BuildConfig.MAPS_ENABLED &&
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    if (!mapsAvailable) {
        OsmMap(height, pins)
        return
    }
    val center = pins.firstOrNull()?.position ?: LatLng(-6.0870, 106.5260)
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(center, 12f)
    }
    val padding = with(LocalDensity.current) { 24.dp.roundToPx() }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(loaded, pins, padding) {
        if (!loaded) return@LaunchedEffect
        val points = pins.map { it.position }.distinct()
        val update = if (points.size < 2) {
            CameraUpdateFactory.newLatLngZoom(center, if (pins.isEmpty()) 12f else 15f)
        } else {
            val bounds = LatLngBounds.builder().apply { points.forEach { include(it) } }.build()
            CameraUpdateFactory.newLatLngBounds(bounds, padding)
        }
        camera.move(update)
    }
    GoogleMap(
        modifier = Modifier.fillMaxWidth().height(height),
        cameraPositionState = camera,
        onMapLoaded = { loaded = true },
        uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = false),
    ) {
        pins.forEach { pin ->
            key(pin.id) {
                Marker(
                    state = rememberUpdatedMarkerState(position = pin.position),
                    title = pin.title,
                    icon = pin.color?.let { BitmapDescriptorFactory.defaultMarker(markerHue(it)) },
                )
            }
        }
    }
}

private fun markerHue(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[0]
}

@Composable
fun MapLegend(pins: List<MapPin>, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        pins.forEach { pin ->
            val color = pin.color ?: return@forEach
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(pin.title.substringBefore(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
