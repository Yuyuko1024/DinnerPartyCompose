package cc.dinnerparty.compose.api.apis

import cc.dinnerparty.compose.api.model.FavoritePlace
import cc.dinnerparty.compose.api.model.FavoriteToggleResponse
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** 当前用户的收藏接口 全部需要登录 */
interface FavoritesApi {

    /** 我的收藏 最近收藏的在前 */
    @GET("api/favorites")
    suspend fun list(): List<FavoritePlace>

    /** 收藏一个地点 重复收藏也返回成功 */
    @POST("api/favorites/{placeId}")
    suspend fun add(@Path("placeId") placeId: Long): FavoriteToggleResponse

    /** 取消收藏 未收藏也返回成功 */
    @DELETE("api/favorites/{placeId}")
    suspend fun remove(@Path("placeId") placeId: Long): FavoriteToggleResponse
}
