package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

data class PublicJourney(
    @SerializedName("public_id") val publicId: String,
    val author: PlaceDiaryAuthor?,
    val title: String,
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    val summary: String?,
    val text: String?,
    @SerializedName("entry_media_ids") val entryMediaIds: List<String>,
    val stops: List<PublicStop>,
    @SerializedName("ai_assisted") val aiAssisted: Boolean,
)

data class PublicStop(
    val id: String,
    val index: Int,
    val name: String,
    val at: String?,
    val address: String?,
    val excerpt: List<PlaceDiaryExcerpt>,
    @SerializedName("media_ids") val mediaIds: List<String>,
    @SerializedName("place_id") val placeId: Long?,
    val unverified: Boolean,
)
