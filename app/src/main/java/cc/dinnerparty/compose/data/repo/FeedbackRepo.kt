package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.BuildConfig
import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.apiCall
import cc.dinnerparty.compose.api.apis.FeedbackApi
import cc.dinnerparty.compose.api.model.FeedbackReceipt
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 意见反馈提交入口。
 * 与 web 的 `submitFeedback` 一样把图片和文字一次性提交，图片在后端统一转码存储。
 */
class FeedbackRepo {

    private val feedbackApi: FeedbackApi by lazy { ApiClient.createService(FeedbackApi::class.java) }

    suspend fun submit(type: String, content: String, images: List<ByteArray> = emptyList()): FeedbackReceipt =
        apiCall {
            feedbackApi.submit(
                type = type.toTextPart(),
                content = content.toTextPart(),
                platform = Platform.toTextPart(),
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})".toTextPart(),
                images = images.mapIndexed { index, bytes ->
                    MultipartBody.Part.createFormData(
                        "images",
                        "feedback-${index + 1}.jpg",
                        bytes.toRequestBody(JpegType)
                    )
                },
            )
        }
}

/** 后端只接受 web / android / ios 三个平台值。 */
private const val Platform = "android"

private fun String.toTextPart(): RequestBody = toRequestBody(TextFieldType)

private val TextFieldType = "text/plain; charset=utf-8".toMediaType()

private val JpegType = "image/jpeg".toMediaType()
