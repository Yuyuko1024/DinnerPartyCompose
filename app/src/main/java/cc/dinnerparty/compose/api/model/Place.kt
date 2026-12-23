package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName

/**
 * 地点，与后端 `Place` 表一一对应，字段全部可空。
 *
 * @param category 分类名。
 * @param perPersonCost 人均，单位元。
 * @param ratingCount / ratingAverage 评价人数与加权平均分（1~4 分制）。
 */
data class Place(
    val id: Long? = null,
    val name: String? = null,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val category: String? = null,
    @SerializedName("per_person_cost") val perPersonCost: Int? = null,
    @SerializedName("creator_id") val creatorId: String? = null,
    @SerializedName("created_time") val createdTime: String? = null,
    @SerializedName("updated_time") val updatedTime: String? = null,
    @SerializedName("updated_by") val updatedBy: String? = null,
    // 后端在 TEXT 列里存 JSON 数组字符串，用 TypeAdapter 解析
    @JsonAdapter(StringListTypeAdapter::class)
    @SerializedName("exterior_images") val exteriorImages: List<String>? = null,
    @JsonAdapter(StringListTypeAdapter::class)
    @SerializedName("menu_images") val menuImages: List<String>? = null,
    // 打卡照片，元素形如 /places/check-in-photos/{id}，展示前要补成完整地址
    @JsonAdapter(StringListTypeAdapter::class)
    @SerializedName("checkin_images") val checkinImages: List<String>? = null,
    @SerializedName("has_vector") val hasVector: Int? = null,
    @SerializedName("vector_updated_at") val vectorUpdatedAt: String? = null,
    val address: String? = null,
    // 以下为联表带出来的展示字段
    @SerializedName("creator_name") val creatorName: String? = null,
    @SerializedName("updated_by_name") val updatedByName: String? = null,
    @SerializedName("checkin_count") val checkInCount: Int = 0,
    @SerializedName("rating_count") val ratingCount: Int? = null,
    @SerializedName("rating_average") val ratingAverage: Double? = null,
    @SerializedName("moderation_status") val moderationStatus: String? = null,
    // 搜索接口带出的与地图中心距离 单位公里
    @SerializedName("distance_km") val distanceKm: Double? = null,
    // 顺路吃接口带出的与路线距离 单位米
    @SerializedName("distance_to_route") val distanceToRoute: Double? = null,
    // 详情接口带出的住民评论（他人已公开的 + 自己那条），列表接口没有这个字段
    val comments: List<PlaceComment>? = null,
    @Transient val aggregateZoom: Int? = null,
    @Transient val aggregateCell: List<Int>? = null,
    @Transient val glyph: Int? = null,
    @Transient val markerOnly: Boolean = false,
)
