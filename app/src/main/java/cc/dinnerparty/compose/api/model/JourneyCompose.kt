package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/** 日记素材里的大概位置，字段与后端 normalizeCenter 一致 */
data class JourneyCenter(
    val name: String = "",
    val city: String = "",
    val lng: Double = 0.0,
    val lat: Double = 0.0,
    val source: String = JourneyCenterSources.Manual,
)

/** 大概位置的来源，与后端 CENTER_SOURCES 一致 */
object JourneyCenterSources {
    const val Current = "current"
    const val Search = "search"
    const val Map = "map"
    const val Place = "place"
    const val Manual = "manual"
}

/** 素材草稿的保存内容，字段与后端 normalizePayload 一致 */
data class JourneyPayload(
    @SerializedName("media_notes") val mediaNotes: Map<String, Map<String, String>>? = null,
    val text: String = "",
    @SerializedName("media_ids")
    val mediaIds: List<String> = emptyList(),
    @SerializedName("start_date")
    val startDate: String = "",
    @SerializedName("end_date")
    val endDate: String = "",
    val center: JourneyCenter? = null,
    @SerializedName("intended_visibility")
    val intendedVisibility: String = JourneyVisibility.Private,
)

/** 保存素材草稿的请求体，新建时 revision 传 0 */
data class ComposeDraftBody(
    val revision: Int,
    val payload: JourneyPayload,
)

/** 保存素材草稿的回执，revision 用在下一次保存 */
data class ComposeDraftReceipt(
    val id: String? = null,
    val revision: Int? = null,
    val status: String? = null,
    val payload: JourneyPayload? = null,
)

/** 日记图片上传回执 */
data class JourneyMediaReceipt(val id: String? = null)

/** 素材草稿的可见性，撰写阶段固定 private */
object JourneyVisibility {
    const val Private = "private"
    const val Public = "public"
}
