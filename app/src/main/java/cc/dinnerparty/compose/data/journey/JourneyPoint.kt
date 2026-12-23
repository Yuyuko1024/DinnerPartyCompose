package cc.dinnerparty.compose.data.journey

import com.google.gson.JsonObject

data class JourneyPoint(val number: Int, val latitude: Double, val longitude: Double)

fun JsonObject.journeyPoints(): List<JourneyPoint> = array("stops").mapIndexedNotNull { index, value ->
    val stop = value.asJsonObject
    val latitude = stop.numberOrNull("lat") ?: return@mapIndexedNotNull null
    val longitude = stop.numberOrNull("lng") ?: return@mapIndexedNotNull null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return@mapIndexedNotNull null
    JourneyPoint(index + 1, latitude, longitude)
}
