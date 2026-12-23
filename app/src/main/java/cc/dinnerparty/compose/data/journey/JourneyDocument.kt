package cc.dinnerparty.compose.data.journey

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.util.UUID

/**
 * 确认日记页的文档操作：直接读写服务端的 snake_case 字段，未识别字段随文档原样往返。
 * 与 web 一致：文档与每个站点都是可以整体替换的 JSON 对象。
 */
object JourneyDoc {

    /** 新建文档，与 web reviewUtils.newDocument 的字段一致 */
    fun newDocument(
        title: String,
        startDate: String,
        endDate: String,
        summary: String,
        mediaIds: List<String>,
        visibility: String,
        sourceText: String,
        center: JsonObject?,
    ): JsonObject {
        val document = JsonObject()
        document.addProperty("title", title)
        document.addProperty("start_date", startDate)
        document.addProperty("end_date", endDate)
        document.addProperty("summary", summary)
        document.add("stops", JsonArray())
        document.add("entry_media_ids", mediaIds.toJsonArray())
        document.add("media_meta", JsonObject())
        document.add("source_input", sourceInput(sourceText, startDate, endDate, center))
        document.addProperty("intended_visibility", visibility)
        return document
    }

    /** 新建站点，与 web reviewUtils.newStop 的默认值一致 */
    fun newStop(): JsonObject {
        val stop = JsonObject()
        stop.addProperty("id", UUID.randomUUID().toString())
        stop.addProperty("name", PendingShop)
        stop.addProperty("note", "")
        stop.add("lng", JsonElementHolder.nullElement())
        stop.add("lat", JsonElementHolder.nullElement())
        stop.add("place_id", JsonElementHolder.nullElement())
        stop.addProperty("address", "")
        stop.addProperty("source", "manual")
        stop.addProperty("confirmed", false)
        stop.addProperty("visit_status", "visited")
        stop.addProperty("at", "")
        stop.addProperty("mood", "")
        stop.add("media_ids", JsonArray())
        stop.add("expenses", JsonArray())
        stop.add("excerpts", JsonArray())
        stop.addProperty("excerpt_edited", "")
        return stop
    }

    private fun sourceInput(
        text: String,
        startDate: String,
        endDate: String,
        center: JsonObject?,
    ): JsonObject {
        val input = JsonObject()
        input.addProperty("text", text)
        input.addProperty("start_date", startDate)
        input.addProperty("end_date", endDate)
        if (center != null) input.add("center", center)
        return input
    }

    /** 服务端预览与保存用的可见性取值 */
    const val Public = "public"
    const val Private = "private"

    /** 还没选定的店名占位，与 web 的「待选店」一致 */
    const val PendingShop = "待选店"
}

/** null 的 JSON 元素，字段需要显式写出 null 而不是省略 */
private object JsonElementHolder {
    fun nullElement(): JsonElement = com.google.gson.JsonNull.INSTANCE
}

/** 列表转 JSON 字符串数组 */
fun List<JsonElement>.toElementArray(): JsonArray {
    val array = JsonArray()
    forEach { array.add(it) }
    return array
}

fun List<String>.toJsonArray(): JsonArray {
    val array = JsonArray()
    forEach { array.add(it) }
    return array
}

/** 文档里的字符串字段，缺省或 null 一律给空串 */
fun JsonObject.str(key: String): String {
    val value = get(key) ?: return ""
    return if (value.isJsonNull) "" else if (value.isJsonPrimitive) value.asString else ""
}

/** 文档里的可空字符串字段 */
fun JsonObject.strOrNull(key: String): String? = str(key).takeIf { it.isNotEmpty() }

/** 文档里的布尔字段 */
fun JsonObject.flag(key: String, fallback: Boolean = false): Boolean {
    val value = get(key) ?: return fallback
    if (!value.isJsonPrimitive) return fallback
    return runCatching { value.asBoolean }.getOrDefault(fallback)
}

/** 文档里的数字字段，缺省为 null */
fun JsonObject.numberOrNull(key: String): Double? {
    val value = get(key) ?: return null
    if (!value.isJsonPrimitive) return null
    return runCatching { value.asDouble }.getOrNull()
}

/** 文档里的整数计数字段 */
fun JsonObject.int(key: String): Int {
    val value = get(key) ?: return 0
    if (!value.isJsonPrimitive) return 0
    return runCatching { value.asInt }.getOrDefault(0)
}

/** 文档里的数组字段，缺省给空数组 */
fun JsonObject.array(key: String): JsonArray {
    val value = get(key)
    return if (value != null && value.isJsonArray) value.asJsonArray else JsonArray()
}

/** 文档里的对象字段 */
fun JsonObject.objOrNull(key: String): JsonObject? {
    val value = get(key)
    return if (value != null && value.isJsonObject) value.asJsonObject else null
}

/** 写入字符串 */
fun JsonObject.putText(key: String, value: String) {
    addProperty(key, value)
}

/** 写入布尔 */
fun JsonObject.putFlag(key: String, value: Boolean) {
    addProperty(key, value)
}

/** 写入可空字符串，null 写成 JSON null */
fun JsonObject.putTextOrNull(key: String, value: String?) {
    if (value == null) add(key, JsonElementHolder.nullElement()) else addProperty(key, value)
}

/** 写入可空数字，null 写成 JSON null */
fun JsonObject.putNumberOrNull(key: String, value: Double?) {
    if (value == null) add(key, JsonElementHolder.nullElement()) else addProperty(key, value)
}

/** 站点是否已经定出经纬度 */
fun JsonObject.located(): Boolean = numberOrNull("lng") != null && numberOrNull("lat") != null

/** 站点是否还需要核对，与 web needsReview 一致 */
fun JsonObject.needsReview(): Boolean = !flag("confirmed")

/** 站点公开时显示的文字：作者修改优先，否则原文摘录用省略号拼接 */
fun JsonObject.stopText(): String {
    val edited = str("excerpt_edited")
    if (edited.isNotEmpty()) return edited
    return array("excerpts").joinToString(ExcerptSeparator) { element ->
        if (element.isJsonObject) element.asJsonObject.str("text") else ""
    }
}

/** 站点文字最初来自的原文摘录 */
fun JsonObject.originalText(): String = array("excerpts").joinToString(ExcerptSeparator) { element ->
    if (element.isJsonObject) element.asJsonObject.str("text") else ""
}

/** 站点媒体 id */
fun JsonObject.stopMediaIds(): List<String> = array("media_ids").mapNotNull { element ->
    runCatching { element.asString }.getOrNull()
}

/** 站点的到访日期部分 yyyy-MM-dd */
fun JsonObject.stopDay(): String = str("at").take(10)

/** 站点的到访时间部分 HH:mm */
fun JsonObject.stopTime(): String = str("at").let { if (it.length > 10) it.substring(11, 16) else "" }

/** 用日期与时间拼出 at 字段，两个都空表示不知道 */
fun stopAt(day: String, time: String): String = when {
    day.isEmpty() -> ""
    time.isEmpty() -> day
    else -> "${day}T$time"
}

/** 两个坐位之间的距离，单位米 */
fun distanceMeters(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Int {
    val rad = Math.PI / 180
    val dLat = (bLat - aLat) * rad
    val dLng = (bLng - aLng) * rad
    val h = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
        kotlin.math.cos(aLat * rad) * kotlin.math.cos(bLat * rad) *
        kotlin.math.sin(dLng / 2) * kotlin.math.sin(dLng / 2)
    return kotlin.math.round(12742000 * kotlin.math.asin(kotlin.math.min(1.0, kotlin.math.sqrt(h)))).toInt()
}

/** 距离文案，与 web formatDistance 一致 */
const val ExcerptSeparator = " …… "

fun JsonObject.moveJourneyStop(id: String, offset: Int) {
    val ordered = array("stops").toMutableList()
    val index = ordered.indexOfFirst { it.asJsonObject.str("id") == id }
    val target = index + offset
    if (index < 0 || target !in ordered.indices) return
    ordered.add(target, ordered.removeAt(index))
    add("stops", ordered.toElementArray())
}

data class JourneyShop(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val placeId: Long? = null,
    val externalId: String = "",
) {
    val source: String get() = when {
        placeId != null -> "local"
        externalId.isNotBlank() -> "amap"
        else -> "manual"
    }
}

fun JsonObject.shopCandidates(): List<JourneyShop> = array("candidates").mapNotNull { element ->
    if (!element.isJsonObject) return@mapNotNull null
    val choice = element.asJsonObject
    JourneyShop(
        name = choice.str("name"),
        address = choice.str("address"),
        latitude = choice.numberOrNull("lat") ?: return@mapNotNull null,
        longitude = choice.numberOrNull("lng") ?: return@mapNotNull null,
        placeId = choice.str("place_id").toLongOrNull(),
        externalId = if (choice.str("source") == "amap") choice.str("id") else "",
    )
}
