package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/** 日记列表、搜索结果与草稿列表共用的一行摘要，字段与后端 summarize / unfinished 对齐 */
data class JourneyRow(
    val id: String,
    val title: String,
    @SerializedName("start_date") val start: String?,
    @SerializedName("end_date") val end: String?,
    val visibility: String?,
    @SerializedName("journey_id") val journeyId: String?,
    val revision: Int? = null,
    @SerializedName("stop_count") val stopCount: Int? = null,
    val places: List<String>? = null,
    @SerializedName("cover_media_id") val coverMediaId: String? = null,
    @SerializedName("public_id") val publicId: String? = null,
    @SerializedName("public_outdated") val publicOutdated: Boolean? = null,
    @SerializedName("media_count") val mediaCount: Int? = null,
    val kind: String? = null,
    @SerializedName("job_id") val jobId: String? = null,
    @SerializedName("job_status") val jobStatus: String? = null,
    val pending: Int? = null,
    @SerializedName("newer_than_review") val newerThanReview: Boolean? = null,
    val failed: Boolean? = null,
    val error: String? = null,
    @SerializedName("compose_draft_id") val composeDraftId: String? = null,
    @SerializedName("base_revision") val baseRevision: Int? = null,
)

data class JourneyMonth(
    val entries: List<JourneyRow>,
    @SerializedName("draft_dates") val draftDates: List<String>,
    @SerializedName("unfinished_count") val unfinished: Int,
)

data class JourneyUnfinished(
    val material: List<JourneyRow>,
    val review: List<JourneyRow>,
    val editing: List<JourneyRow>,
    val generating: List<JourneyRow>,
    val count: Int = 0,
)

/** 丢弃素材草稿请求体 */
data class ComposeDeleteBody(val revision: Int)

/** 丢弃确认页草稿请求体 */
data class DraftDeleteBody(@SerializedName("draft_revision") val draftRevision: Int)

/** 删除日记请求体 */
data class EntryDeleteBody(@SerializedName("base_revision") val baseRevision: Int)
