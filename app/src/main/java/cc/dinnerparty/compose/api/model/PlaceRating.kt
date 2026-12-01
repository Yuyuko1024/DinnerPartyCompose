package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/**
 * 地点评价汇总，与后端 `ratingSummaryAdapter` 一致。
 *
 * @param distribution 键为 1~4 的分值，值为该档人数。
 */
data class RatingSummary(
    val count: Int = 0,
    val average: Double? = null,
    val tier: String? = null,
    val distribution: Map<String, Int>? = null,
) {

    /** 某一档的人数 */
    fun countOf(score: Int): Int = distribution?.get(score.toString()) ?: 0

    /** 最高一档的人数，分布条按它取比例 */
    fun maxCount(): Int = distribution?.values?.maxOrNull()?.coerceAtLeast(1) ?: 1
}

/** 当前用户自己的评价 */
data class RatingMine(
    val score: Int = 0,
    val source: String? = null,
    @SerializedName("updated_at") val updatedAt: Long? = null,
)

/** 今日评价额度，按北京时间 0 点重置 */
data class RatingQuota(
    val limit: Int = 0,
    val used: Int = 0,
    val remaining: Int = 0,
    @SerializedName("place_counted") val placeCounted: Boolean = false,
    @SerializedName("resets_at") val resetsAt: Long? = null,
)

/** GET 返回的完整状态，游客没有 mine 与 quota */
data class PlaceRatingState(
    @SerializedName("place_id") val placeId: Long? = null,
    val summary: RatingSummary? = null,
    val mine: RatingMine? = null,
    val quota: RatingQuota? = null,
)

/**
 * 提交或撤回评价的回包。
 *
 * 后端有时给 `{state:{...}}`，有时直接给一整套状态，两种都接。
 */
data class RatingWriteResponse(
    val state: PlaceRatingState? = null,
    @SerializedName("place_id") val placeId: Long? = null,
    val summary: RatingSummary? = null,
    val mine: RatingMine? = null,
    val quota: RatingQuota? = null,
) {

    /** 统一成状态对象 */
    fun toState(): PlaceRatingState = state
        ?: PlaceRatingState(placeId = placeId, summary = summary, mine = mine, quota = quota)
}

/** 提交评价的请求体，request_id 用于服务端幂等 */
data class RatingDraft(
    val score: Int,
    @SerializedName("request_id") val requestId: String,
)
