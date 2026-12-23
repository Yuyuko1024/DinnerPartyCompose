package cc.dinnerparty.compose.data.repo

import cc.dinnerparty.compose.api.model.RestoreJourneyBody
import cc.dinnerparty.compose.api.model.CopyJourneyBody
import cc.dinnerparty.compose.api.model.WithdrawJourneyBody
import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.apiCall
import cc.dinnerparty.compose.api.apis.JourneyApi
import cc.dinnerparty.compose.api.model.JourneyGenerateBody
import cc.dinnerparty.compose.api.model.JourneyJob
import kotlinx.coroutines.delay
import cc.dinnerparty.compose.api.model.ComposeDeleteBody
import cc.dinnerparty.compose.api.model.ComposeDraftBody
import cc.dinnerparty.compose.api.model.DraftDeleteBody
import cc.dinnerparty.compose.api.model.EntryDeleteBody
import cc.dinnerparty.compose.api.model.JourneyCommitBody
import cc.dinnerparty.compose.api.model.JourneyCommitReceipt
import cc.dinnerparty.compose.api.model.JourneyDraftBody
import cc.dinnerparty.compose.api.model.JourneyDraftReceipt
import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.CoverMapBody
import cc.dinnerparty.compose.api.model.ShareOptions
import cc.dinnerparty.compose.api.model.JourneyPayload
import cc.dinnerparty.compose.api.model.JourneyPreviewBody
import cc.dinnerparty.compose.api.model.JourneyPreviewReceipt
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** 日记素材的上传与保存 */
class JourneyRepo(api: JourneyApi? = null) {

    private val journeyApi: JourneyApi by lazy { api ?: ApiClient.createService(JourneyApi::class.java) }

    suspend fun publicJourney(id: String) = apiCall { journeyApi.publicJourney(id) }

    suspend fun month(month: java.time.YearMonth) = apiCall {
        journeyApi.calendar(month.atDay(1).toString(), month.atEndOfMonth().toString())
    }

    suspend fun capabilities() = apiCall { journeyApi.capabilities() }

    suspend fun generate(id: String, body: JourneyGenerateBody) = apiCall { journeyApi.generate(id, body) }

    suspend fun awaitJob(id: String, onProgress: (JourneyJob) -> Unit): JourneyJob {
        while (true) {
            val job = apiCall { journeyApi.job(id) }
            onProgress(job)
            if (job.status != "queued" && job.status != "running") return job
            delay(2000)
        }
    }

    suspend fun mediaIds() = apiCall { journeyApi.media() }.map { requireNotNull(it.id) }

    suspend fun unfinished() = apiCall { journeyApi.unfinished() }

    suspend fun entry(id: String) = apiCall { journeyApi.entry(id) }

    suspend fun share(id: String, options: ShareOptions) = apiCall { journeyApi.share(id, options) }

    suspend fun coverMap(id: String, revision: Int, ids: List<String>) = apiCall {
        journeyApi.coverMap(id, CoverMapBody(revision, ids)).use { it.bytes() }
    }

    suspend fun photo(id: String) = apiCall { journeyApi.photo(id).use { it.bytes() } }

    suspend fun pendingEdit(entry: JourneyEntry) = unfinished().editing.firstOrNull {
        it.journeyId == entry.id && it.baseRevision == entry.revision
    }

    suspend fun revisions(id: String) = apiCall { journeyApi.revisions(id) }

    suspend fun restore(id: String, revision: Int, baseRevision: Int) = apiCall {
        journeyApi.restore(id, RestoreJourneyBody(revision, baseRevision))
    }

    suspend fun copyEntry(document: JsonObject) = apiCall {
        journeyApi.copyEntry(CopyJourneyBody(document))
    }

    suspend fun withdraw(id: String, version: Int) = apiCall {
        journeyApi.withdraw(id, WithdrawJourneyBody(version))
    }

    suspend fun composeDraft(id: String) = apiCall { journeyApi.composeDraft(id) }

    suspend fun search(query: String, visibility: String) = apiCall { journeyApi.search(query, visibility) }

    /** 上传一张图片，返回私人图片空间里的图片 id */
    suspend fun uploadImage(bytes: ByteArray): String {
        val body = bytes.toRequestBody(JpegType)
        val part = MultipartBody.Part.createFormData("image", "journey.jpg", body)
        return apiCall { journeyApi.uploadMedia(part) }.id ?: error("journey media id missing")
    }

    /** 保存素材草稿，返回服务端的新 revision */
    suspend fun saveDraft(id: String, revision: Int, payload: JourneyPayload): Int =
        apiCall { journeyApi.putCompose(id, ComposeDraftBody(revision, payload)) }.revision
            ?: error("compose revision missing")

    /** 读取手动整理的草稿 */
    suspend fun getDraft(id: String): JourneyDraftReceipt = apiCall { journeyApi.getDraft(id) }

    /** 保存手动整理的草稿，返回服务端回执里的新 revision 与文档 */
    suspend fun putDraft(
        id: String,
        revision: Int,
        document: JsonObject,
        journeyId: String? = null,
        baseRevision: Int? = null,
        composeDraftId: String? = null,
        composeRevision: Int? = null,
    ): JourneyDraftReceipt = apiCall {
        journeyApi.putDraft(
            id,
            JourneyDraftBody(
                revision = revision,
                document = document,
                journeyId = journeyId,
                baseRevision = baseRevision,
                composeDraftId = composeDraftId,
                composeRevision = composeRevision,
            ),
        )
    }

    /** 预览公开后的数量统计 */
    suspend fun preview(id: String, revision: Int, visibility: String): JourneyPreviewReceipt =
        apiCall { journeyApi.mapPreview(id, JourneyPreviewBody(revision, visibility)) }

    /** 保存并按可见性公开或转私密 */
    suspend fun commit(
        id: String,
        requestId: String,
        revision: Int,
        visibility: String,
        previewHash: String,
    ): JourneyCommitReceipt = apiCall {
        journeyApi.commit(id, JourneyCommitBody(requestId, revision, visibility, previewHash))
    }

    /** 丢弃素材草稿 */
    suspend fun deleteCompose(id: String, revision: Int) = apiCall {
        journeyApi.deleteCompose(id, ComposeDeleteBody(revision))
    }

    /** 丢弃确认页草稿 */
    suspend fun deleteDraft(id: String, revision: Int) = apiCall {
        journeyApi.deleteDraft(id, DraftDeleteBody(revision))
    }

    /** 删除日记 */
    suspend fun deleteEntry(id: String, revision: Int) = apiCall {
        journeyApi.deleteEntry(id, EntryDeleteBody(revision))
    }
}

private val JpegType = "image/jpeg".toMediaType()
