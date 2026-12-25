package org.umn.tanipadu.ui.components

import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.MaterialTheme
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun OsmMap(height: Dp, pins: List<MapPin>) {
    val context = LocalContext.current
    val padding = with(LocalDensity.current) { 56.dp.roundToPx() }
    val mapView = remember(context) {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = context.cacheDir.resolve("osmdroid")
            osmdroidTileCache = context.cacheDir.resolve("osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
        }
    }
    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }
    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxWidth().height(height).clip(MaterialTheme.shapes.large),
        update = { map ->
            map.overlays.removeAll { it is Marker }
            val points = pins.map { GeoPoint(it.lat, it.lng) }
            pins.zip(points).forEach { (pin, point) ->
                map.overlays.add(Marker(map).apply {
                    position = point
                    title = pin.title
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    pin.color?.let { tint -> icon.constantState?.newDrawable(map.resources)?.mutate()?.let { own -> own.setTint(tint.toArgb()); icon = own } }
                })
            }
            val distinct = points.distinctBy { it.latitude to it.longitude }
            if (distinct.size < 2) {
                map.controller.setZoom(if (pins.isEmpty()) 12.0 else 15.0)
                map.controller.setCenter(distinct.firstOrNull() ?: GeoPoint(-6.0870, 106.5260))
            } else {
                map.post { map.zoomToBoundingBox(BoundingBox.fromGeoPoints(distinct), false, padding) }
            }
            map.invalidate()
        },
    )
}
