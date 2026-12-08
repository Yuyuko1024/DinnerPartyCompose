package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/**
 * 住民评论，字段与后端 `commentsForPlace` 返回的一致。
 *
 * 每人每店一条；`status` 为 visible 时公开，其余只有自己看得到。
 * `mine` 由服务端按当前 viewer 标记。
 */
data class PlaceComment(
    val id: Long? = null,
    @SerializedName("place_id") val placeId: Long? = null,
    @SerializedName("user_id") val userId: String? = null,
    val username: String? = null,
    val content: String? = null,
    val status: String? = null,
    // 后端给的是 ISO 8601 字符串（如 2026-12-08T14:03:54.974Z），不是时间戳
    val time: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    val mine: Boolean = false,
) {

    /** 这条评论是否还需要审核 */
    val reviewing: Boolean
        get() = status == StatusChecking || status == StatusPending

    companion object {
        const val StatusVisible = "visible"
        const val StatusChecking = "checking"
        const val StatusPending = "pending"
        const val StatusRejected = "rejected"
    }
}

/** 提交评论的请求体 */
data class CommentDraft(
    @SerializedName("place_id") val placeId: Long,
    val content: String,
)

/** 提交评论的回包 */
data class CommentReceipt(val comment: PlaceComment? = null)

/** 删除评论的回包 */
data class CommentDeleteReceipt(val success: Boolean = false)
