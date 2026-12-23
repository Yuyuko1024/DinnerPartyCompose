package cc.dinnerparty.compose.api.model

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class JourneyEntry(
    val id: String,
    val revision: Int,
    val document: JsonObject,
    val visibility: String?,
    val publication: JourneyPublicationState?,
)

data class JourneyRevision(
    val revision: Int,
    @SerializedName("created_at") val createdAt: String,
)

data class RestoreJourneyBody(
    val revision: Int,
    @SerializedName("base_revision") val baseRevision: Int,
)

data class CopyJourneyBody(val document: JsonObject)

data class WithdrawJourneyBody(val version: Int)
