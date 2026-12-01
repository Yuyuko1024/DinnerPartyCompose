package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.apiCall
import cc.dinnerparty.compose.api.apis.FavoritesApi
import cc.dinnerparty.compose.api.apis.UserFavoritesApi
import cc.dinnerparty.compose.api.model.FavoriteToggleResponse
import cc.dinnerparty.compose.api.model.UserFavoritesResponse

/** 住民收藏夹数据入口 */
class UserFavoritesRepo {

    private val api: UserFavoritesApi by lazy {
        ApiClient.createService(UserFavoritesApi::class.java)
    }

    private val mineApi: FavoritesApi by lazy {
        ApiClient.createService(FavoritesApi::class.java)
    }

    /** 某位住民的收藏夹 最近收藏的在前 */
    suspend fun getUserFavorites(id: String): UserFavoritesResponse =
        apiCall { api.getUserFavorites(id) }

    /** 我收藏了哪些地点 */
    suspend fun getFavoriteIds(): Set<Long> =
        apiCall { mineApi.list() }
            .mapNotNull { it.placeId }
            .toSet()

    /** 收藏一个地点 */
    suspend fun addFavorite(placeId: Long): FavoriteToggleResponse =
        apiCall { mineApi.add(placeId) }

    /** 取消收藏 */
    suspend fun removeFavorite(placeId: Long): FavoriteToggleResponse =
        apiCall { mineApi.remove(placeId) }
}
