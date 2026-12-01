package cc.dinnerparty.compose.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import cc.dinnerparty.compose.api.model.Place

/** 把地点交给已安装的地图应用去导航 */
object MapNavigation {

    /** 优先唤起高德 失败再退回系统 geo 协议 */
    fun start(context: Context, place: Place): Boolean {
        val latitude = place.latitude ?: return false
        val longitude = place.longitude ?: return false
        val label = place.name.orEmpty()
        if (open(context, amapUri(context, latitude, longitude, label))) return true
        return open(context, geoUri(latitude, longitude, label))
    }

    private fun amapUri(context: Context, latitude: Double, longitude: Double, label: String): Uri {
        val builder = Uri.Builder()
            .scheme("androidamap")
            .authority("route")
            .appendPath("plan")
            .appendQueryParameter("sourceApplication", context.packageName)
            .appendQueryParameter("dlat", latitude.toString())
            .appendQueryParameter("dlon", longitude.toString())
            .appendQueryParameter("dev", "0")
        if (label.isNotBlank()) builder.appendQueryParameter("dname", label)
        return builder.build()
    }

    private fun geoUri(latitude: Double, longitude: Double, label: String): Uri {
        val point = "$latitude,$longitude"
        val builder = Uri.Builder().scheme("geo").encodedPath(point)
        builder.appendQueryParameter("q", if (label.isBlank()) point else "$point($label)")
        return builder.build()
    }

    private fun open(context: Context, uri: Uri): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
