package cc.dinnerparty.compose.api.model

import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

/** 手动整理的草稿，document 原样保存服务端文档，未识别字段会一并回写 */
data class JourneyDraftBody(
    @SerializedName("draft_revision")
    val revision: Int,
    val document: JsonObject,
    @SerializedName("journey_id")
    val journeyId: String? = null,
    @SerializedName("base_revision")
    val baseRevision: Int? = null,
    @SerializedName("compose_draft_id")
    val composeDraftId: String? = null,
    @SerializedName("compose_revision")
    val composeRevision: Int? = null,
)

/** 草稿读写回执 */
data class JourneyDraftReceipt(
    val visibility: String? = null,
    val id: String? = null,
    val revision: Int? = null,
    @SerializedName("journey_id")
    val journeyId: String? = null,
    @SerializedName("base_revision")
    val baseRevision: Int? = null,
    val document: JsonObject? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null,
)

/** 公开预览的请求体，visibility 决定预览哪一套公开内容 */
data class JourneyPreviewBody(
    @SerializedName("draft_revision")
    val revision: Int,
    val visibility: String,
    @SerializedName("as_copy")
    val asCopy: Boolean = false,
)

/** 公开预览的数量统计，页面用来说明会新增/关联多少地点照片 */
data class JourneyPreviewCounts(
    val link: Int = 0,
    val create: Int = 0,
    val conflict: Int = 0,
    @SerializedName("public_stops")
    val publicStops: Int = 0,
    @SerializedName("public_photos")
    val publicPhotos: Int = 0,
    @SerializedName("private_photos")
    val privatePhotos: Int = 0,
    @SerializedName("empty_public")
    val emptyPublic: Boolean = false,
)

/** 当前公开状态 */
data class JourneyPublicationState(
    @SerializedName("public_id")
    val publicId: String? = null,
    val status: String? = null,
    val version: Int? = null,
    @SerializedName("linked_places") val linkedPlaces: Int = 0,
    val outdated: Boolean = false,
)

/** 公开预览回执，保存时要用 preview_hash 校验预览是否过期 */
data class JourneyPreviewReceipt(
    val links: List<JsonObject>? = null,
    val body: JsonObject? = null,
    @SerializedName("preview_id")
    val previewId: String? = null,
    @SerializedName("preview_hash")
    val previewHash: String? = null,
    val visibility: String? = null,
    val counts: JourneyPreviewCounts? = null,
    val publication: JourneyPublicationState? = null,
)

/** 保存并公开的请求体，request_id 需 16~80 位字母数字下划线短横线 */
data class JourneyCommitBody(
    @SerializedName("request_id")
    val requestId: String,
    @SerializedName("draft_revision")
    val revision: Int,
    val visibility: String,
    @SerializedName("preview_hash")
    val previewHash: String,
    @SerializedName("as_copy")
    val asCopy: Boolean = false,
)

/** 保存并公开的回执 */
data class JourneyCommitReceipt(
    @SerializedName("journey_id")
    val journeyId: String? = null,
    val revision: Int? = null,
    val visibility: String? = null,
    val linked: Int? = null,
    @SerializedName("created_place_ids")
    val createdPlaceIds: List<Long>? = null,
    @SerializedName("public_id")
    val publicId: String? = null,
    @SerializedName("publication_version")
    val publicationVersion: Int? = null,
)
