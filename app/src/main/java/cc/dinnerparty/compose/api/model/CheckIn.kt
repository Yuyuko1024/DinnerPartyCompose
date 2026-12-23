package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

data class CheckInFix(
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val timestamp: Long,
) {
    @SerializedName("coordSystem") val coordSystem = "GCJ-02"
    @SerializedName("source") val source = "native"

    fun isFresh(now: Long): Boolean =
        now - timestamp in 0L..10_000L && accuracy > 0f && accuracy <= 50f
}

data class CheckInReceipt(
    @SerializedName("id") val id: String?,
    @SerializedName("reviews") val reviews: Map<String, String>?,
    @SerializedName("rating_saved") val ratingSaved: Boolean,
    @SerializedName("rating_error") val ratingError: String?,
    @SerializedName("rating_retryable") val ratingRetryable: Boolean?,
) {
    fun canRetry(score: Int?) = score != null && !ratingSaved && ratingRetryable != false
}
