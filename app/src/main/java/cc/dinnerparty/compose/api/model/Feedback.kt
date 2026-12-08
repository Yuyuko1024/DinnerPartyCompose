package cc.dinnerparty.compose.api.model

/**
 * 提交反馈/举报的回执。
 * 后端 `POST api/feedback` 成功返回 201 `{ id }`。
 */
data class FeedbackReceipt(
    val id: Long? = null,
)
