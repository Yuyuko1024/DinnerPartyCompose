package cc.dinnerparty.compose.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** 一次定位结果，[accuracy] 单位是米，未知为 null。 */
data class LocationFix(val lat: Double, val lng: Double, val accuracy: Float? = null)

/**
 * 把最近一次定位上报给后端，与 web 的 locationReport.js 同一套节流：
 * 同一凭证下移动超过 [ReportMoveMeters]，或上次是粗定位而这次明显更准时才再报。
 * 失败后不立即重试，等换账号或新位置。
 */
class LocationReporter(private val send: suspend (Double, Double) -> Unit) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var token: String? = null
    private var latest: LocationFix? = null
    private var sent: LocationFix? = null
    private var sentToken: String? = null
    private var failed: LocationFix? = null
    private var failedToken: String? = null
    private var inFlight = false

    /** 登录态变化，未登录传 null。 */
    fun setAuth(token: String?) {
        this.token = token
        failed = null
        failedToken = null
        flush()
    }

    /** 定位到新位置，登录前的定位会留到登录后补报。 */
    fun located(fix: LocationFix) {
        if (!fix.lat.isFinite() || !fix.lng.isFinite()) return
        latest = fix
        flush()
    }

    /** 停止后台上报。 */
    fun dispose() {
        scope.cancel()
    }

    private fun flush() {
        val current = latest ?: return
        val auth = token ?: return
        if (inFlight) return
        if (failed == current && failedToken == auth) return
        if (sentToken == auth) {
            val last = sent
            if (last != null && !worthReporting(last, current)) return
        }
        inFlight = true
        scope.launch {
            try {
                send(current.lat, current.lng)
                sent = current
                sentToken = auth
                failed = null
                failedToken = null
            } catch (error: Exception) {
                failed = current
                failedToken = auth
            } finally {
                inFlight = false
                // 上报期间来了新位置或换了账号：按最新状态再看一次
                flush()
            }
        }
    }
}

/** 位置变化够远，或从粗定位变精确，才值得再上报一次。 */
private fun worthReporting(sent: LocationFix, next: LocationFix): Boolean {
    if (distanceMeters(sent, next) >= ReportMoveMeters) return true
    val sentCoarse = sent.accuracy == null || sent.accuracy > CoarseAccuracyMeters
    return sentCoarse && next.accuracy != null && next.accuracy <= PreciseAccuracyMeters
}

/** 两个坐标之间的球面距离，单位米。 */
private fun distanceMeters(from: LocationFix, to: LocationFix): Double {
    val lat1 = Math.toRadians(from.lat)
    val lat2 = Math.toRadians(to.lat)
    val deltaLat = Math.toRadians(to.lat - from.lat)
    val deltaLng = Math.toRadians(to.lng - from.lng)
    val h = sin(deltaLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(deltaLng / 2).pow(2)
    return 2 * EarthRadiusMeters * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/** 上次上报后移动超过这个距离才再报。 */
private const val ReportMoveMeters = 200.0

/** 精度差于这个值算粗定位。 */
private const val CoarseAccuracyMeters = 200f

/** 精度好于这个值算明显更准。 */
private const val PreciseAccuracyMeters = 100f

/** 地球平均半径，单位米。 */
private const val EarthRadiusMeters = 6_371_000.0
