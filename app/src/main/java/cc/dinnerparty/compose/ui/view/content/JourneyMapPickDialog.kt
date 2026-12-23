package cc.dinnerparty.compose.ui.view.content

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.api.model.JourneyCenterSources
import cc.dinnerparty.compose.data.model.MapDefaults
import cc.dinnerparty.compose.data.repo.AmapRepo
import cc.dinnerparty.compose.ui.view.component.AmapView
import cc.dinnerparty.compose.utils.LocationClient
import cc.dinnerparty.compose.utils.LocationResult
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.LatLng
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import kotlinx.coroutines.launch

/**
 * 地图选点 独立于主地图的一个高德视图
 * 图钉固定在屏幕中心 拖动地图对准后确认
 */
@Composable
fun JourneyMapPickDialog(
    visible: Boolean,
    center: JourneyCenter?,
    onPicked: (JourneyCenter) -> Unit,
    onDismissRequest: () -> Unit,
) {
    if (!visible) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AmapRepo(context) }
    val locator = remember { LocationClient(context) }
    var map by remember { mutableStateOf<AMap?>(null) }
    var reading by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { locator.destroy() }
    }

    /* 打开时对准已知位置 没有已知位置再尝试定位 */
    LaunchedEffect(map) {
        val amap = map ?: return@LaunchedEffect
        val known = center?.takeIf { it.lng != 0.0 || it.lat != 0.0 }
        if (known != null) {
            amap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(known.lat, known.lng), MapPickZoom)
            )
            return@LaunchedEffect
        }
        if (!hasLocationPermission(context)) {
            amap.moveCamera(defaultCamera())
            return@LaunchedEffect
        }
        locator.requestOnce { result ->
            val position = (result as? LocationResult.Success)?.position
            amap.moveCamera(
                if (position == null) defaultCamera()
                else CameraUpdateFactory.newLatLngZoom(position, MapPickZoom)
            )
        }
    }

    fun pick() {
        val amap = map ?: return
        if (reading) return
        reading = true
        val target = amap.cameraPosition.target
        scope.launch {
            val address = runCatching { repo.regeo(target) }.getOrDefault("")
            reading = false
            onPicked(
                JourneyCenter(
                    name = address,
                    lng = target.longitude,
                    lat = target.latitude,
                    source = JourneyCenterSources.Map,
                )
            )
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AmapView(
                modifier = Modifier.fillMaxSize(),
                onMapReady = { amap -> map = amap },
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(MapPickBarSize)
                        .clip(CircleShape)
                        .background(SaltTheme.colors.popup)
                        .clickable(onClick = onDismissRequest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.place_card_close),
                        modifier = Modifier.size(18.dp),
                        tint = SaltTheme.colors.subText,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.journey_location_pick_map),
                    color = SaltTheme.colors.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Icon(
                imageVector = Icons.Filled.Place,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = -MapPickPinLift)
                    .size(MapPickPinSize),
                tint = SaltTheme.colors.highlight,
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.journey_map_pick_hint),
                    modifier = Modifier
                        .clip(SaltTheme.shapes.small)
                        .background(SaltTheme.colors.subBackground)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    color = SaltTheme.colors.text,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MapPickButtonHeight)
                        .clip(SaltTheme.shapes.small)
                        .background(SaltTheme.colors.highlight)
                        .clickable(enabled = !reading, onClick = ::pick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (reading) R.string.journey_map_pick_reading
                            else R.string.journey_map_pick_confirm
                        ),
                        color = SaltTheme.colors.onHighlight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** 是否已拿到定位权限 */
private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
}

/** 没有已知位置时的默认视角 */
private fun defaultCamera() = CameraUpdateFactory.newLatLngZoom(
    LatLng(MapDefaults.Latitude, MapDefaults.Longitude),
    MapDefaults.Zoom,
)

private const val MapPickZoom = 16f
private val MapPickPinSize = 40.dp
private val MapPickPinLift = 18.dp
private val MapPickBarSize = 36.dp
private val MapPickButtonHeight = 48.dp
