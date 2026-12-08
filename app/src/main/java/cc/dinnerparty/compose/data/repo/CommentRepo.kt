package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.apiCall
import cc.dinnerparty.compose.api.apis.CommentApi
import cc.dinnerparty.compose.api.model.CommentDeleteReceipt
import cc.dinnerparty.compose.api.model.CommentDraft
import cc.dinnerparty.compose.api.model.CommentReceipt

/** 住民评论数据入口，写操作都要登录 */
class CommentRepo {

    private val api: CommentApi by lazy {
        ApiClient.createService(CommentApi::class.java)
    }

    /** 提交或修改自己的评论 */
    suspend fun submit(placeId: Long, content: String): CommentReceipt =
        apiCall { api.submit(CommentDraft(placeId = placeId, content = content)) }

    /** 删除自己的评论 */
    suspend fun delete(commentId: Long): CommentDeleteReceipt =
        apiCall { api.delete(commentId) }
}
