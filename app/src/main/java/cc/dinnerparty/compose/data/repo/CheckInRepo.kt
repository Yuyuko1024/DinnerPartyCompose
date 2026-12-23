package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.apis.PlaceApi
import cc.dinnerparty.compose.api.model.CheckInFix
import cc.dinnerparty.compose.api.model.CheckInReceipt
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

internal class CheckInDraft(
    val description: String = "",
    val score: Int? = null,
    val photos: List<ByteArray> = emptyList(),
) {
    val requestId = UUID.randomUUID().toString()

    fun payload(fix: CheckInFix?, now: Long): JsonObject = JsonObject().apply {
        addProperty("request_id", requestId)
        addProperty("description", description)
        addProperty("score", score)
        if (fix != null) {
            require(fix.isFresh(now))
            add("fix", gson.toJsonTree(fix))
            addProperty("sent_at", now)
        }
    }
}

internal class CheckInRepo(
    private val api: PlaceApi = ApiClient.createService(PlaceApi::class.java),
) {
    suspend fun submit(
        placeId: Long,
        draft: CheckInDraft,
        fix: CheckInFix?,
        hasReceipt: Boolean,
    ): CheckInReceipt? {
        val parts = draft.photos.mapIndexed { index, bytes ->
            MultipartBody.Part.createFormData(
                "photos", "photo-$index.jpg", bytes.toRequestBody("image/jpeg".toMediaType())
            )
        }
        val payload = draft.payload(fix, System.currentTimeMillis()).toString()
        val response = api.checkIn(placeId, payload.toRequestBody("text/plain".toMediaType()), parts)
        if (response.isSuccessful) {
            return response.body()?.takeUnless { it.id.isNullOrBlank() } ?: throw IOException()
        }
        val failure = response.errorBody()?.use { gson.fromJson(it.string(), JsonObject::class.java) }
        val code = failure?.get("code")?.asString
        if (fix == null && !hasReceipt && code == "CHECK_IN_LOCATION_INVALID") return null
        throw ApiException(response.code(), failure?.get("error")?.asString)
    }
}

private val gson = Gson()
