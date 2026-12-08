package cc.dinnerparty.compose.api.apis

import cc.dinnerparty.compose.api.model.CommentDeleteReceipt
import cc.dinnerparty.compose.api.model.CommentDraft
import cc.dinnerparty.compose.api.model.CommentReceipt
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Path

/** 住民评论接口，都要登录 */
interface CommentApi {

    /** 提交或修改自己的评论（先要有一条评价，否则后端 400） */
    @POST("comments")
    suspend fun submit(@Body draft: CommentDraft): CommentReceipt

    /** 删除自己的评论 */
    @DELETE("comments/{id}")
    suspend fun delete(@Path("id") id: Long): CommentDeleteReceipt
}
