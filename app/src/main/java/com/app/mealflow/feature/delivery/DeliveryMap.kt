package com.app.mealflow.feature.delivery

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/** A latitude/longitude pair; kept as a plain class so screens do not depend on the map library. */
data class LatLng(val latitude: Double, val longitude: Double)

/**
 * A map of the delivery: the route driven so far, the driver's last position and the delivery location. Tiles come from OpenStreetMap
 * (free, no key), cached on the phone. For heavy use switch to a paid tile provider; nothing else in the app changes.
 */
@Composable
fun DeliveryMap(driver: LatLng?, destination: LatLng?, path: List<LatLng>, driverLabel: String, destinationLabel: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val routeColor = MaterialTheme.colorScheme.primary.toArgb()
    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            // the map sits inside a scrolling screen: while a finger is on the map, the map (not the list) moves
            setOnTouchListener { v, _ -> v.parent?.requestDisallowInterceptTouchEvent(true); false }
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    AndroidView(
        factory = { map },
        modifier = modifier.fillMaxWidth().height(240.dp).clip(MaterialTheme.shapes.medium),
        update = { m ->
            m.overlays.clear()
            val points = mutableListOf<GeoPoint>()
            if (path.size >= 2) {
                val line = Polyline().apply {
                    setPoints(path.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = routeColor
                    outlinePaint.strokeWidth = 8f
                }
                m.overlays.add(line)
                points += line.actualPoints
            }
            destination?.let {
                val p = GeoPoint(it.latitude, it.longitude)
                m.overlays.add(Marker(m).apply { position = p; title = destinationLabel; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
                points += p
            }
            driver?.let {
                val p = GeoPoint(it.latitude, it.longitude)
                m.overlays.add(Marker(m).apply { position = p; title = driverLabel; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
                points += p
            }
            if (points.size >= 2) m.post { m.zoomToBoundingBox(BoundingBox.fromGeoPoints(points), false, 90) }
            else if (points.size == 1) { m.controller.setZoom(16.0); m.controller.setCenter(points[0]) }
            m.invalidate()
        },
    )
}
