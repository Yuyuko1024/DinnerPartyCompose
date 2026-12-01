package cc.dinnerparty.compose.api.apis

import cc.dinnerparty.compose.api.model.PlaceRatingState
import cc.dinnerparty.compose.api.model.RatingDraft
import cc.dinnerparty.compose.api.model.RatingWriteResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

/** 地点评价接口，读游客可用，写需要登录 */
interface PlaceRatingApi {

    /** 汇总、我的评价与今日额度 */
    @GET("api/ratings/places/{placeId}")
    suspend fun getRating(@Path("placeId") placeId: Long): PlaceRatingState

    /** 评价或改评价 计入当日额度 */
    @PUT("api/ratings/places/{placeId}")
    suspend fun rate(
        @Path("placeId") placeId: Long,
        @Body body: RatingDraft,
    ): RatingWriteResponse

    /** 撤回我的评价 已用额度不返还 */
    @DELETE("api/ratings/places/{placeId}")
    suspend fun withdraw(@Path("placeId") placeId: Long): RatingWriteResponse
}
