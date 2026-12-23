package cc.dinnerparty.compose.data.repo

import android.content.Context
import cc.dinnerparty.compose.data.model.AddressHit
import com.amap.api.maps.model.LatLng
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItem
import com.amap.api.services.geocoder.GeocodeResult
import com.amap.api.services.geocoder.GeocodeSearch
import com.amap.api.services.geocoder.RegeocodeQuery
import com.amap.api.services.geocoder.RegeocodeResult
import com.amap.api.services.poisearch.PoiSearch
import com.amap.api.services.poisearch.PoiResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/** 日记地址搜索与逆地理 走客户端内置的高德 SDK 不走后端代理 */
class AmapRepo(context: Context) {

    private val appContext = context.applicationContext

    /** 按关键词全国搜地址 */
    suspend fun search(query: String): List<AddressHit> =
        suspendCancellableCoroutine { continuation ->
            val poiQuery = PoiSearch.Query(query, "", "").apply {
                setPageSize(PoiPageSize)
                setPageNum(1)
            }
            val search = try {
                PoiSearch(appContext, poiQuery)
            } catch (error: Exception) {
                continuation.resumeWithException(error)
                return@suspendCancellableCoroutine
            }
            search.setOnPoiSearchListener(object : PoiSearch.OnPoiSearchListener {
                override fun onPoiSearched(result: PoiResult?, code: Int) {
                    if (code != AMapException.CODE_AMAP_SUCCESS) {
                        continuation.resumeWithException(
                            IllegalStateException("AMap search failed with code $code")
                        )
                        return
                    }
                    continuation.resume(result?.pois.orEmpty().mapNotNull { it.toHit() })
                }

                override fun onPoiItemSearched(item: PoiItem?, code: Int) = Unit
            })
            search.searchPOIAsyn()
        }

    /** 坐标转地址 失败时返回空串由调用方兜底 */
    suspend fun regeo(position: LatLng): String =
        suspendCancellableCoroutine { continuation ->
            val search = try {
                GeocodeSearch(appContext)
            } catch (error: Exception) {
                continuation.resumeWithException(error)
                return@suspendCancellableCoroutine
            }
            search.setOnGeocodeSearchListener(object : GeocodeSearch.OnGeocodeSearchListener {
                override fun onRegeocodeSearched(result: RegeocodeResult?, code: Int) {
                    if (code != AMapException.CODE_AMAP_SUCCESS) {
                        continuation.resumeWithException(
                            IllegalStateException("AMap regeo failed with code $code")
                        )
                        return
                    }
                    continuation.resume(result?.regeocodeAddress?.formatAddress.orEmpty())
                }

                override fun onGeocodeSearched(result: GeocodeResult?, code: Int) = Unit
            })
            search.getFromLocationAsyn(
                RegeocodeQuery(
                    LatLonPoint(position.latitude, position.longitude),
                    RegeoRadius,
                    GeocodeSearch.AMAP
                )
            )
        }
}

/** 高德地点转地址搜索结果 */
private fun PoiItem.toHit(): AddressHit? {
    val point = latLonPoint ?: return null
    val title = title?.takeIf { it.isNotBlank() } ?: return null
    if (abs(point.latitude) > 90.0 || abs(point.longitude) > 180.0) return null
    val fallback = listOfNotNull(provinceName, cityName, adName)
        .joinToString("")
        .takeIf { it.isNotBlank() }
    return AddressHit(
        name = title,
        address = snippet?.takeIf { it.isNotBlank() } ?: fallback.orEmpty(),
        city = cityName.orEmpty(),
        latitude = point.latitude,
        longitude = point.longitude,
    )
}

private const val PoiPageSize = 20
private const val RegeoRadius = 300f
