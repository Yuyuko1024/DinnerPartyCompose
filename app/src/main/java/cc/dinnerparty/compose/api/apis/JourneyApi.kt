package cc.dinnerparty.compose.api.apis

import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.CoverMapBody
import cc.dinnerparty.compose.api.model.ShareOptions
import cc.dinnerparty.compose.api.model.ShareResult
import okhttp3.ResponseBody
import cc.dinnerparty.compose.api.model.JourneyPublicationState
import cc.dinnerparty.compose.api.model.JourneyRevision
import cc.dinnerparty.compose.api.model.RestoreJourneyBody
import cc.dinnerparty.compose.api.model.CopyJourneyBody
import cc.dinnerparty.compose.api.model.WithdrawJourneyBody
import cc.dinnerparty.compose.api.model.PublicJourney
import cc.dinnerparty.compose.api.model.JourneyCapabilities
import cc.dinnerparty.compose.api.model.JourneyGenerateBody
import cc.dinnerparty.compose.api.model.JourneyJob
import cc.dinnerparty.compose.api.model.ComposeDraftBody
import cc.dinnerparty.compose.api.model.ComposeDraftReceipt
import cc.dinnerparty.compose.api.model.JourneyCommitBody
import cc.dinnerparty.compose.api.model.JourneyCommitReceipt
import cc.dinnerparty.compose.api.model.JourneyDraftBody
import cc.dinnerparty.compose.api.model.JourneyDraftReceipt
import cc.dinnerparty.compose.api.model.JourneyMediaReceipt
import cc.dinnerparty.compose.api.model.JourneyPreviewBody
import cc.dinnerparty.compose.api.model.JourneyPreviewReceipt
import okhttp3.MultipartBody
import retrofit2.http.Query
import cc.dinnerparty.compose.api.model.JourneyMonth
import cc.dinnerparty.compose.api.model.JourneyUnfinished
import cc.dinnerparty.compose.api.model.JourneyRow
import cc.dinnerparty.compose.api.model.ComposeDeleteBody
import cc.dinnerparty.compose.api.model.DraftDeleteBody
import cc.dinnerparty.compose.api.model.EntryDeleteBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

interface JourneyApi {

    @GET("api/public/journeys/{id}")
    suspend fun publicJourney(@Path("id") id: String): PublicJourney

    @GET("api/journeys/capabilities")
    suspend fun capabilities(): JourneyCapabilities

    @POST("api/journeys/compose-drafts/{id}/generate")
    suspend fun generate(@Path("id") id: String, @Body body: JourneyGenerateBody): JourneyJob

    @GET("api/journeys/jobs/{id}")
    suspend fun job(@Path("id") id: String): JourneyJob

    @GET("api/journeys/calendar")
    suspend fun calendar(@Query("from") from: String, @Query("to") to: String): JourneyMonth

    @GET("api/journeys/media")
    suspend fun media(): List<JourneyMediaReceipt>

    @GET("api/journeys/unfinished")
    suspend fun unfinished(): JourneyUnfinished

    @GET("api/journeys/compose-drafts/{id}")
    suspend fun composeDraft(@Path("id") id: String): ComposeDraftReceipt

    @GET("api/journeys/{id}")
    suspend fun entry(@Path("id") id: String): JourneyEntry

    @POST("api/journeys/{id}/share")
    suspend fun share(@Path("id") id: String, @Body options: ShareOptions): ShareResult

    @POST("api/journeys/{id}/cover-map")
    suspend fun coverMap(@Path("id") id: String, @Body body: CoverMapBody): ResponseBody

    @GET("api/journeys/media/{id}")
    suspend fun photo(@Path("id") id: String): ResponseBody

    @GET("api/journeys/{id}/revisions")
    suspend fun revisions(@Path("id") id: String): List<JourneyRevision>

    @POST("api/journeys/{id}/restore")
    suspend fun restore(@Path("id") id: String, @Body body: RestoreJourneyBody): JourneyEntry

    @POST("api/journeys")
    suspend fun copyEntry(@Body body: CopyJourneyBody): JourneyEntry

    @HTTP(method = "DELETE", path = "api/journeys/{id}/publication", hasBody = true)
    suspend fun withdraw(@Path("id") id: String, @Body body: WithdrawJourneyBody): JourneyPublicationState

    @GET("api/journeys/search")
    suspend fun search(@Query("q") query: String, @Query("visibility") visibility: String): List<JourneyRow>

    /** 上传一张日记图片，服务端再转成 webp */
    @Multipart
    @POST("api/journeys/media")
    suspend fun uploadMedia(@Part image: MultipartBody.Part): JourneyMediaReceipt

    /** 保存素材草稿，revision 与后端不一致会返回 409 */
    @PUT("api/journeys/compose-drafts/{id}")
    suspend fun putCompose(
        @Path("id") id: String,
        @Body body: ComposeDraftBody,
    ): ComposeDraftReceipt

    /** 读取手动整理的草稿 */
    @GET("api/journeys/drafts/{id}")
    suspend fun getDraft(@Path("id") id: String): JourneyDraftReceipt

    /** 保存手动整理的草稿，revision 与后端不一致会返回 409 */
    @PUT("api/journeys/drafts/{id}")
    suspend fun putDraft(
        @Path("id") id: String,
        @Body body: JourneyDraftBody,
    ): JourneyDraftReceipt

    /** 预览公开后的地图动作与数量，保存时要回传 preview_hash */
    @POST("api/journeys/drafts/{id}/map-preview")
    suspend fun mapPreview(
        @Path("id") id: String,
        @Body body: JourneyPreviewBody,
    ): JourneyPreviewReceipt

    /** 保存草稿并按可见性公开或转私密 */
    @POST("api/journeys/drafts/{id}/commit")
    suspend fun commit(
        @Path("id") id: String,
        @Body body: JourneyCommitBody,
    ): JourneyCommitReceipt

    /** 丢弃素材草稿，revision 与后端不一致会返回 409 */
    @HTTP(method = "DELETE", path = "api/journeys/compose-drafts/{id}", hasBody = true)
    suspend fun deleteCompose(
        @Path("id") id: String,
        @Body body: ComposeDeleteBody,
    )

    /** 丢弃确认页草稿，revision 与后端不一致会返回 409 */
    @HTTP(method = "DELETE", path = "api/journeys/drafts/{id}", hasBody = true)
    suspend fun deleteDraft(
        @Path("id") id: String,
        @Body body: DraftDeleteBody,
    )

    /** 删除日记及其历史版本，base_revision 与后端不一致会返回 409 */
    @HTTP(method = "DELETE", path = "api/journeys/{id}", hasBody = true)
    suspend fun deleteEntry(
        @Path("id") id: String,
        @Body body: EntryDeleteBody,
    )
}
