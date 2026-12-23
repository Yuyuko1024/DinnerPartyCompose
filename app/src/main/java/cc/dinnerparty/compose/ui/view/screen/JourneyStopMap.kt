package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.journey.numberOrNull
import cc.dinnerparty.compose.data.journey.str
import cc.dinnerparty.compose.ui.view.component.AmapView
import cc.dinnerparty.compose.ui.view.component.MapMarker
import cc.dinnerparty.compose.ui.view.component.MapRoute
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.google.gson.JsonArray
import com.moriafly.salt.ui.SaltTheme

@Composable
internal fun JourneyStopMap(stops: JsonArray, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ReviewCard {
        OutlineAction(stringResource(R.string.journey_map_preview)) { open = !open }
        if (!open) return@ReviewCard
        val markers = stops.mapIndexedNotNull { index, element ->
            val stop = element.asJsonObject
            val lat = stop.numberOrNull("lat") ?: return@mapIndexedNotNull null
            val lng = stop.numberOrNull("lng") ?: return@mapIndexedNotNull null
            MapMarker(index.toLong() + 1, LatLng(lat, lng), "${index + 1} · ${stop.str("name")}", false)
        }
        if (markers.isEmpty()) {
            Text(stringResource(R.string.journey_map_empty), color = SaltTheme.colors.subText)
            return@ReviewCard
        }
        var map by remember { mutableStateOf<AMap?>(null) }
        var size by remember { mutableStateOf(IntSize.Zero) }
        val points = markers.map { it.position }
        AmapView(
            modifier = Modifier.fillMaxWidth().height(208.dp).onSizeChanged { size = it },
            markers = markers,
            routes = listOf(MapRoute(points, selected = false)),
            onMapReady = { map = it },
            onMarkerClick = { select(it.id.toInt() - 1) },
        )
        LaunchedEffect(map, points, size) {
            if (size.width == 0 || size.height == 0) return@LaunchedEffect
            val camera = if (points.distinct().size == 1) CameraUpdateFactory.newLatLngZoom(points.first(), 16f)
            else {
                val bounds = LatLngBounds.builder()
                points.forEach { bounds.include(it) }
                CameraUpdateFactory.newLatLngBounds(bounds.build(), size.width, size.height, minOf(size.width, size.height) / 6)
            }
            map?.moveCamera(camera)
        }
    }
}
