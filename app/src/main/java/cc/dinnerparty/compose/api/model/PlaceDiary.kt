package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/**
 * 地点相关日记的一页，接口 `GET places/{id}/diaries`。
 *
 * 只包含仍处于公开状态的日记片段，同一篇日记多次到访同一个地点会合并成一条。
 */
data class PlaceDiaryPage(
    val total: Int = 0,
    val items: List<PlaceDiary> = emptyList(),
    @SerializedName("next_cursor") val nextCursor: String? = null,
)

/** 一篇相关日记的卡片内容。 */
data class PlaceDiary(
    @SerializedName("public_id") val publicId: String = "",
    val title: String? = null,
    /** 单日到访的日期 */
    @SerializedName("record_date") val recordDate: String? = null,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    val author: PlaceDiaryAuthor? = null,
    /** 这篇日记里到访该地点的片段 */
    val stops: List<PlaceDiaryStop> = emptyList(),
    /** 摘要里的图片 id，最多三张 */
    @SerializedName("media_ids") val mediaIds: List<String> = emptyList(),
)

/** 日记作者，头像地址可能为空。 */
data class PlaceDiaryAuthor(
    val id: String? = null,
    val username: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("has_avatar") val hasAvatar: Boolean = false,
)

/** 日记里到一个地点的片段。 */
data class PlaceDiaryStop(
    @SerializedName("stop_id") val stopId: String? = null,
    @SerializedName("record_date") val recordDate: String? = null,
    val excerpt: List<PlaceDiaryExcerpt> = emptyList(),
    @SerializedName("media_ids") val mediaIds: List<String> = emptyList(),
)

/** 片段里的一段文字，`kind` 为 `quote` 或 `edited`。 */
data class PlaceDiaryExcerpt(
    val kind: String? = null,
    val text: String? = null,
)
