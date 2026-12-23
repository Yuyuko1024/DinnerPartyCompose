package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

data class ShareOptions(
    @SerializedName("stop_ids") val ids: List<String> = emptyList(),
    @SerializedName("include_notes") val notes: Boolean = false,
    @SerializedName("include_expenses") val expenses: Boolean = false,
    val platform: String = "小红书",
    val style: String = "自然",
    val min: Int = 100,
    val max: Int = 500,
    @SerializedName("base_revision") val revision: Int? = null,
)

data class CoverMapBody(
    @SerializedName("base_revision") val revision: Int,
    @SerializedName("stop_ids") val ids: List<String>,
)

data class ShareResult(
    val revision: Int,
    val text: String,
    val generated: Boolean,
    val unsupported: List<ShareClaim>,
    val options: ShareOptions,
    val cover: ShareCover,
)

data class ShareClaim(val text: String)

data class ShareCover(
    val title: String,
    @SerializedName("start_date") val start: String,
    @SerializedName("end_date") val end: String,
    val caption: String,
    val stops: List<ShareStop>,
)

data class ShareStop(
    val id: String,
    val name: String,
    val text: String,
    val at: String,
    @SerializedName("media_ids") val photos: List<String>,
    val lat: Double? = null,
    val lng: Double? = null,
) {
    val located get() = lat != null && lng != null
}
