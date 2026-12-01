package cc.dinnerparty.compose.api.model

import com.google.gson.annotations.SerializedName

/** 当前用户的一条收藏 */
data class FavoritePlace(
    @SerializedName("place_id") val placeId: Long? = null,
    val name: String? = null,
    val category: String? = null,
)

/** 收藏或取消收藏的结果 */
data class FavoriteToggleResponse(
    val success: Boolean? = null,
    @SerializedName("place_id") val placeId: Long? = null,
)
