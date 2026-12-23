package cc.dinnerparty.compose.utils

import android.content.Context
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.CheckInFix
import com.amap.api.location.AMapLocation
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.amap.api.maps.CoordinateConverter
import com.amap.api.maps.model.LatLng
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.math.ceil

internal suspend fun locateCheckIn(context: Context): CheckInFix {
    var best = Float.POSITIVE_INFINITY
    val fixes = callbackFlow {
        val client = AMapLocationClient(context.applicationContext)
        try {
            client.setLocationOption(AMapLocationClientOption().apply {
                setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy)
                setLocationCacheEnable(false)
                setNeedAddress(false)
                setInterval(2000L)
            })
            client.setLocationListener { location ->
                if (location?.errorCode == 0) trySend(location)
            }
            client.startLocation()
            awaitClose()
        } finally {
            client.stopLocation()
            client.onDestroy()
        }
    }
    val result = withTimeoutOrNull(15_000L) {
        fixes.first { location ->
            val fix = CheckInFix(location.latitude, location.longitude, location.accuracy, location.time)
            if (fix.accuracy > 0f) best = minOf(best, fix.accuracy)
            fix.isFresh(System.currentTimeMillis())
        }
    }
    if (result != null) {
        val raw = LatLng(result.latitude, result.longitude)
        val position = when (result.coordType) {
            AMapLocation.COORD_TYPE_GCJ02 -> raw
            AMapLocation.COORD_TYPE_WGS84 -> CoordinateConverter(context)
                .from(CoordinateConverter.CoordType.GPS).coord(raw).convert()
            else -> null
        } ?: throw IOException(context.getString(R.string.location_error_failed))
        return CheckInFix(position.latitude, position.longitude, result.accuracy, result.time)
    }
    val reason = if (best.isFinite() && best > 50f) {
        context.getString(R.string.check_in_inaccurate, ceil(best).toInt())
    } else {
        context.getString(R.string.location_error_failed)
    }
    throw IOException(reason)
}
