package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.apiCall
import cc.dinnerparty.compose.api.apis.PlaceRatingApi
import cc.dinnerparty.compose.api.model.PlaceRatingState
import cc.dinnerparty.compose.api.model.RatingDraft
import java.util.UUID

/** 地点评价数据入口 */
class PlaceRatingRepo {

    private val api: PlaceRatingApi by lazy {
        ApiClient.createService(PlaceRatingApi::class.java)
    }

    /** 读汇总与我的评价 */
    suspend fun getState(placeId: Long): PlaceRatingState =
        apiCall { api.getRating(placeId) }

    /** 评价或改评价 */
    suspend fun rate(placeId: Long, score: Int): PlaceRatingState =
        apiCall {
            api.rate(placeId, RatingDraft(score = score, requestId = UUID.randomUUID().toString()))
        }.toState()

    /** 撤回评价 */
    suspend fun withdraw(placeId: Long): PlaceRatingState =
        apiCall { api.withdraw(placeId) }.toState()
}
