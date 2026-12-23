package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.journey.JourneyPoint
import cc.dinnerparty.compose.ui.view.component.EndpointIconSpec
import cc.dinnerparty.compose.ui.view.component.endpointIcon
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.PolylineOptions
import com.moriafly.salt.ui.SaltTheme

class JourneyMapMode(
    private val openPlace: (Long) -> Unit = {},
    private val leave: () -> Unit = {},
) {
    var title by mutableStateOf<String?>(null)
        private set
    var points by mutableStateOf(emptyList<JourneyPoint>())
        private set

    fun show(name: String, stops: List<JourneyPoint>, placeId: Long? = null) {
        title = name
        points = if (placeId == null) stops else emptyList()
        if (placeId != null) openPlace(placeId)
    }

    fun close() {
        if (title == null) return
        title = null
        points = emptyList()
        leave()
    }
}

@Composable
internal fun JourneyReturn(mode: JourneyMapMode, modifier: Modifier = Modifier) {
    val title = mode.title ?: return
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 12.dp)) {
        JourneyButton(stringResource(R.string.journey_return, title), onClick = mode::close)
    }
}

@Composable
internal fun JourneyMapLayer(map: AMap, points: List<JourneyPoint>) {
    if (points.isEmpty()) return
    val density = LocalDensity.current.density
    val fill = SaltTheme.colors.highlight.toArgb()
    val text = SaltTheme.colors.onHighlight.toArgb()
    val positions = remember(points) { points.map { LatLng(it.latitude, it.longitude) } }
    DisposableEffect(map, points, fill, text, density) {
        val markers = points.mapIndexed { index, point ->
            val icon = endpointIcon(density, EndpointIconSpec(point.number.toString(), fill, text), 34f)
            map.addMarker(
                MarkerOptions().position(positions[index]).icon(icon)
                    .anchor(0.5f, 0.5f).zIndex(300f).infoWindowEnable(false)
            )
        }
        val route = if (positions.distinct().size > 1) {
            map.addPolyline(
                PolylineOptions().addAll(positions).color(fill).width(4 * density)
                    .setDottedLine(true).zIndex(150f)
            )
        } else null
        onDispose {
            route?.remove()
            markers.forEach { it?.remove() }
        }
    }
    LaunchedEffect(map, positions, density) {
        val camera = if (positions.distinct().size == 1) {
            CameraUpdateFactory.newLatLngZoom(positions.first(), 16f)
        } else {
            val bounds = LatLngBounds.builder()
            positions.forEach { bounds.include(it) }
            val edge = (54 * density).toInt()
            CameraUpdateFactory.newLatLngBoundsRect(bounds.build(), edge, edge, edge, (178 * density).toInt())
        }
        map.animateCamera(camera)
    }
}
