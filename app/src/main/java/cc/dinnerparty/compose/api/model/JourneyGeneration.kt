package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

data class JourneyCapabilities(
    @SerializedName("text_ai") val text: Boolean,
    @SerializedName("vision_ai") val vision: Boolean,
    @SerializedName("amap_export") val mapExport: Boolean = false,
)

data class JourneyGenerateBody(
    @SerializedName("compose_revision") val revision: Int,
    @SerializedName("request_id") val requestId: String,
    @SerializedName("text_only") val textOnly: Boolean,
)

data class JourneyJob(
    val id: String,
    val status: String,
    @SerializedName("draft_id") val draftId: String?,
    val error: String?,
)
