package cc.dinnerparty.compose.api.apis

import cc.dinnerparty.compose.api.model.FeedbackReceipt
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/**
 * 意见反馈接口，与 web 的 `feedbackApi.submitFeedback` 同一条路由。
 *
 * 后端（`backend/modules/feedback/routes/feedback.js`）：
 * multipart 字段 `type` / `content` / `platform` / `app_version`，图片字段 `images`（最多 4 张），
 * 需要登录，成功返回 201 `{ id }`；24 小时内最多 10 条（429）。
 */
interface FeedbackApi {

    @Multipart
    @POST("api/feedback")
    suspend fun submit(
        @Part("type") type: RequestBody,
        @Part("content") content: RequestBody,
        @Part("platform") platform: RequestBody,
        @Part("app_version") appVersion: RequestBody,
        @Part images: List<MultipartBody.Part>,
    ): FeedbackReceipt
}
