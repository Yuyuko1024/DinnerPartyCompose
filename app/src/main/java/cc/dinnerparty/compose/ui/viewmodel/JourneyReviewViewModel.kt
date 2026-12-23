package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.JourneyCommitReceipt
import cc.dinnerparty.compose.api.model.JourneyPreviewReceipt
import cc.dinnerparty.compose.data.journey.moveJourneyStop
import cc.dinnerparty.compose.data.journey.JourneyShop
import cc.dinnerparty.compose.data.journey.JourneyDoc
import cc.dinnerparty.compose.data.journey.JourneySpan
import cc.dinnerparty.compose.data.journey.objOrNull
import cc.dinnerparty.compose.data.journey.addExcerpt
import cc.dinnerparty.compose.data.journey.array
import cc.dinnerparty.compose.data.journey.originalText
import cc.dinnerparty.compose.data.journey.putFlag
import cc.dinnerparty.compose.data.journey.stopMediaIds
import cc.dinnerparty.compose.data.journey.stopText
import cc.dinnerparty.compose.data.journey.putNumberOrNull
import cc.dinnerparty.compose.data.journey.putText
import cc.dinnerparty.compose.data.journey.str
import cc.dinnerparty.compose.data.journey.toElementArray
import cc.dinnerparty.compose.data.journey.toJsonArray
import cc.dinnerparty.compose.data.journey.stopAt
import cc.dinnerparty.compose.data.repo.JourneyRepo
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/** 进入确认页时带入的内容，来自撰写页「不用整理，自己写」 */
data class JourneyReviewSeed(
    val text: String,
    val startDate: String,
    val endDate: String,
    val mediaIds: List<String>,
    val center: JsonObject?,
    val composeDraftId: String?,
    val composeRevision: Int?,
    val visibility: String,
    val mediaNotes: Map<String, Map<String, String>>,
)

/** 草稿同步状态，文案与 web 的 SYNC_TEXT 一一对应 */
enum class JourneySyncKind {
    None,
    Saved,
    Waiting,
    Saving,
    Offline,
    Conflict,
    Pending,
}

/** 公开预览的取数状态 */
enum class JourneyPreviewState {
    None,
    Loading,
    Ready,
    Stale,
    Error,
}

/** 确认日记页的状态 */
data class JourneyReviewState(
    val ready: Boolean = false,
    val editingSaved: Boolean = false,
    val document: JsonObject? = null,
    val dirty: Boolean = false,
    val sync: JourneySyncKind = JourneySyncKind.None,
    val syncMessage: String? = null,
    val error: String? = null,
    val message: String? = null,
    val preview: JourneyPreviewReceipt? = null,
    val previewState: JourneyPreviewState = JourneyPreviewState.None,
    val saving: Boolean = false,
    val uploading: Int = 0,
    /** 保存成功 由界面提示并离开 */
    val done: JourneyCommitReceipt? = null,
) {
    val visibility: String
        get() = document?.str("intended_visibility")?.takeIf { it == JourneyDoc.Public }
            ?: JourneyDoc.Private

    /** 预览给出的公开统计 只在公开时使用 */
    val counts: cc.dinnerparty.compose.api.model.JourneyPreviewCounts?
        get() = preview?.counts?.takeIf { preview.visibility == visibility && previewState == JourneyPreviewState.Ready }

    val conflict: Int
        get() = counts?.conflict ?: 0
}

/**
 * 确认日记：编辑文档、自动保存草稿、取公开预览并按可见性保存。
 * 草稿 id 在本地生成，新建时 revision 从 0 开始，与 web 的 useJourneyDraft 一致。
 */
class JourneyReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = JourneyRepo()

    private val _uiState = MutableStateFlow(JourneyReviewState())
    val uiState: StateFlow<JourneyReviewState> = _uiState.asStateFlow()

    private var document: JsonObject = JsonObject()

    private var draftId: String? = null

    private var revision = 0

    private var syncedText: String? = null

    private var composeDraftId: String? = null

    private var composeRevision: Int? = null

    private var saveJob: Job? = null

    private var previewJob: Job? = null

    private var pendingCommit: PendingCommit? = null

    private val persistLock = Mutex()

    /** 从撰写页带入的内容新建文档并开始同步 */
    fun start(seed: JourneyReviewSeed) {
        if (_uiState.value.ready) return
        document = JourneyDoc.newDocument(
            title = title(),
            startDate = seed.startDate,
            endDate = seed.endDate,
            summary = seed.text.take(SummaryLimit),
            mediaIds = seed.mediaIds,
            visibility = seed.visibility,
            sourceText = seed.text,
            center = seed.center,
        )
        val meta = JsonObject()
        seed.mediaNotes.forEach { (id, note) ->
            note["kind"]?.let { kind ->
                meta.add(id, JsonObject().apply {
                    putText("kind", kind)
                    putText("kind_source", "user")
                })
            }
        }
        document.add("media_meta", meta)
        draftId = UUID.randomUUID().toString()
        composeDraftId = seed.composeDraftId
        composeRevision = seed.composeRevision
        syncedText = null
        _uiState.update {
            it.copy(
                ready = true,
                document = document,
                dirty = true,
                sync = JourneySyncKind.Waiting,
            )
        }
        scheduleSave()
    }

    private var journeyId: String? = null
    private var baseRevision: Int? = null

    fun startBlank(day: String) {
        reset()
        start(JourneyReviewSeed("", day, day, emptyList(), null, null, null, JourneyDoc.Public, emptyMap()))
    }

    suspend fun editEntry(id: String, makePublic: Boolean = false) {
        val entry = repo.entry(id)
        val pending = repo.pendingEdit(entry)
        if (pending != null) {
            restore(pending.id)
            if (makePublic) setVisibility(JourneyDoc.Public)
            return
        }
        val restored = entry.document
        reset()
        draftId = UUID.randomUUID().toString()
        journeyId = id
        baseRevision = entry.revision
        restored.putText("intended_visibility", if (makePublic) JourneyDoc.Public else entry.visibility ?: JourneyDoc.Private)
        document = restored
        _uiState.value = JourneyReviewState(
            ready = true,
            document = restored,
            editingSaved = true,
            dirty = makePublic,
            sync = if (makePublic) JourneySyncKind.Waiting else JourneySyncKind.None,
        )
        if (makePublic) scheduleSave()
    }

    suspend fun restore(id: String) {
        val receipt = repo.getDraft(id)
        val restored = requireNotNull(receipt.document)
        val version = requireNotNull(receipt.revision)
        reset()
        draftId = id
        journeyId = receipt.journeyId
        baseRevision = receipt.baseRevision
        revision = version
        document = restored
        syncedText = restored.toString()
        _uiState.value = JourneyReviewState(
            ready = true,
            document = restored,
            editingSaved = journeyId != null,
            sync = JourneySyncKind.Saved,
        )
        schedulePreview()
    }

    fun reset() {
        saveJob?.cancel()
        previewJob?.cancel()
        pendingCommit = null
        document = JsonObject()
        journeyId = null
        baseRevision = null
        draftId = null
        revision = 0
        syncedText = null
        composeDraftId = null
        composeRevision = null
        _uiState.value = JourneyReviewState()
    }

    fun setTitle(value: String) = edit { it.putText("title", value.take(TitleLimit)) }

    fun setSummary(value: String) = edit { it.putText("summary", value.take(SummaryLimit)) }

    fun setPublicText(value: String) = edit { it.putText("public_text", value.take(SummaryLimit)) }

    fun setVisibility(value: String) = edit { it.putText("intended_visibility", value) }

    /** 改开始日期时按 web 规则把结束日期顶到同一天 */
    fun setStartDate(value: String) = edit { doc ->
        doc.putText("start_date", value)
        if (doc.str("end_date") < value) doc.putText("end_date", value)
    }

    fun setEndDate(value: String) = edit { it.putText("end_date", value) }

    fun setStopName(id: String, value: String) = editStop(id) { it.putText("name", value.take(NameLimit)) }

    fun setStopMood(id: String, value: String) = editStop(id) { it.putText("mood", value) }

    fun setStopCategory(id: String, value: String) =
        editStop(id) { it.putText("category", value.take(CategoryLimit)) }

    /** 把一句未归属的原话补到某一站文字末尾 */
    fun assignExcerpt(span: JourneySpan, stopId: String) = editStop(stopId) { stop ->
        val source = document.objOrNull("source_input")?.str("text").orEmpty()
        stop.addExcerpt(span, source)
    }

    /** 改这一站的文字，规则与 web 一致：等于原文不算编辑，清空则把原文退回待归属 */
    fun setStopText(id: String, value: String) = editStop(id) { stop ->
        when {
            value == stop.originalText() -> stop.putText("excerpt_edited", "")
            value.isEmpty() -> {
                stop.putText("excerpt_edited", "")
                stop.add("excerpts", JsonArray())
            }
            else -> stop.putText("excerpt_edited", value.take(StopTextLimit))
        }
    }

    /** 改到访时间，日期为空时不会记录成行程第一天 */
    fun setStopAt(id: String, day: String, time: String) = editStop(id) { stop ->
        stop.putText("at", stopAt(day, time.takeIf { day.isNotEmpty() } ?: ""))
        stop.putText("at_source", "")
    }

    fun setStopMapLink(id: String, value: Boolean) = editStop(id) { it.putFlag("map_link", value) }

    /** 选店后视为已核对，字段与 web placeToStop 的本地地点一致 */
    fun setStopPlace(id: String, shop: JourneyShop) = editStop(id) { stop ->
        stop.putText("name", shop.name.take(NameLimit))
        stop.putText("address", shop.address)
        stop.putNumberOrNull("lng", shop.longitude)
        stop.putNumberOrNull("lat", shop.latitude)
        stop.addProperty("place_id", shop.placeId)
        stop.putText("source", shop.source)
        stop.putText("external_id", shop.externalId)
        stop.remove("duplicate_ack")
        stop.remove("suggested_id")
        stop.putFlag("confirmed", true)
        stop.putText("visit_status", "visited")
        stop.putText("location_resolution", "pending")
        stop.putFlag("needs_choice", false)
        stop.add("candidates", JsonArray())
    }

    fun acknowledge(id: String, placeId: Long) = editStop(id) { stop ->
        val ids = stop.array("duplicate_ack")
        if (ids.none { it.asLong == placeId }) ids.add(placeId)
        stop.add("duplicate_ack", ids)
    }

    fun removeStop(id: String) = edit { document ->
        removeStopFrom(document, id)
    }

    /** 上移或下移一站，越界时不动 */
    fun moveStop(id: String, offset: Int) = edit { document ->
        document.moveJourneyStop(id, offset)
    }

    /** 在末尾补一个待选店，返回新站点 id */
    fun addStop(after: String?): String {
        val stop = JourneyDoc.newStop()
        edit { document ->
            val stops = document.array("stops")
            val ordered = stops.toMutableList()
            val index = after?.let { indexOfStop(stops, it) + 1 } ?: 0
            ordered.add(index, stop)
            document.add("stops", ordered.toElementArray())
        }
        return stop.str("id")
    }

    fun addExpense(id: String) = editStop(id) { stop ->
        val expenses = stop.array("expenses")
        if (expenses.size() >= ExpenseLimit) return@editStop
        val expense = JsonObject()
        expense.putText("amount", "")
        expense.putText("note", "")
        expenses.add(expense)
        stop.add("expenses", expenses)
    }

    fun setExpenseAmount(id: String, index: Int, value: String) = editStop(id) { stop ->
        updateExpense(stop, index) { it.putText("amount", value.take(AmountLimit)) }
    }

    fun setExpenseNote(id: String, index: Int, value: String) = editStop(id) { stop ->
        updateExpense(stop, index) { it.putText("note", value.take(ExpenseNoteLimit)) }
    }

    fun removeExpense(id: String, index: Int) = editStop(id) { stop ->
        val expenses = stop.array("expenses")
        if (index !in 0 until expenses.size()) return@editStop
        expenses.remove(index)
        stop.add("expenses", expenses)
    }

    /** 上传成功后把图片追加到整篇照片里 */
    suspend fun addPhoto(bytes: ByteArray, stopId: String?) {
        val id = draftId
        if (document.array("entry_media_ids").size() >= EntryPhotoLimit) throw ReviewError(text(R.string.journey_review_max_photos))
        _uiState.update { it.copy(uploading = it.uploading + 1) }
        try {
            val mediaId = repo.uploadImage(bytes)
            if (draftId != id) return
            edit { doc ->
                val ids = doc.array("entry_media_ids")
                ids.add(mediaId)
                doc.add("entry_media_ids", ids)
            }
            if (stopId != null) assignPhotoToStop(mediaId, stopId)?.let { throw ReviewError(it) }
        } finally {
            if (draftId == id) _uiState.update { it.copy(uploading = it.uploading - 1) }
        }
    }

    /** 从本篇移出这张照片，同时解除各站的引用与公开白名单 */
    fun removeEntryPhoto(mediaId: String) = edit { document ->
        document.add("entry_media_ids", withoutId(document.array("entry_media_ids"), mediaId))
        document.add("public_media_ids", withoutId(document.array("public_media_ids"), mediaId))
        document.array("stops").forEach { element ->
            if (!element.isJsonObject) return@forEach
            val stop = element.asJsonObject
            stop.add("media_ids", withoutId(stop.array("media_ids"), mediaId))
        }
    }

    /** 未放到地点的整篇照片在公开时切换是否公开 */
    fun togglePhotoPublic(mediaId: String) = edit { document ->
        val ids = document.array("public_media_ids")
        val published = ids.any { runCatching { it.asString }.getOrNull() == mediaId }
        document.add(
            "public_media_ids",
            if (published) withoutId(ids, mediaId) else ids.toMutableList().also { it.add(JsonPrimitive(mediaId)) }
                .toElementArray(),
        )
    }

    /** 把整篇照片放到某一站，超过每站上限时整批不归并提示 */
    fun assignPhotoToStop(mediaId: String, stopId: String): String? {
        val stops = document.array("stops")
        val index = indexOfStop(stops, stopId)
        if (index < 0) return null
        val refs = stops[index].asJsonObject.stopMediaIds()
        if (mediaId in refs) return null
        if (refs.size >= StopPhotoLimit) return text(R.string.journey_review_max_stop_photos, StopPhotoLimit)
        val entry = document.array("entry_media_ids")
        val append = entry.none { it.asString == mediaId }
        if (append && entry.size() >= EntryPhotoLimit) return text(R.string.journey_review_max_photos)
        edit { doc ->
            if (append) doc.add("entry_media_ids", doc.array("entry_media_ids").apply { add(mediaId) })
            doc.array("stops")[index].asJsonObject.add("media_ids", (refs + mediaId).toJsonArray())
        }
        return null
    }

    /** 从某一站移出照片，照片仍留在本篇 */
    fun unassignPhoto(mediaId: String, stopId: String) = editStop(stopId) { stop ->
        stop.add("media_ids", withoutId(stop.array("media_ids"), mediaId))
    }

    /** 自动保存失败后手动重试 */
    fun retrySync() {
        if (pendingCommit != null) {
            save()
            return
        }
        if (_uiState.value.sync != JourneySyncKind.Conflict) {
            _uiState.update { it.copy(sync = JourneySyncKind.Waiting, syncMessage = null) }
        }
        scheduleSave()
    }

    /** 草稿冲突时另存为新草稿 */
    fun forkDraft() {
        draftId = UUID.randomUUID().toString()
        revision = 0
        syncedText = null
        _uiState.update { it.copy(sync = JourneySyncKind.Waiting, syncMessage = null, error = null) }
        scheduleSave()
    }

    /** 保存并公开或转私密 */
    fun save() {
        val state = _uiState.value
        val doc = state.document ?: return
        if (state.saving || state.uploading > 0 || doc.array("stops").size() > StopLimit) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching { commitNow(state.visibility) }
                .onSuccess { receipt ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            dirty = false,
                            sync = JourneySyncKind.Saved,
                            done = receipt,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            error = failureText(error),
                            sync = if (pendingCommit != null) JourneySyncKind.Pending else if (error is ApiException && error.httpCode in 400 until 500) {
                                JourneySyncKind.Waiting
                            } else {
                                it.sync
                            },
                        )
                    }
                }
        }
    }

    /** 保存成功、提示已显示后清掉一次性结果 */
    fun consumeDone() {
        _uiState.update { it.copy(done = null) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /** 离开页面时取消后台任务 */
    override fun onCleared() {
        saveJob?.cancel()
        previewJob?.cancel()
        super.onCleared()
    }

    private fun edit(change: (JsonObject) -> Unit) {
        if (_uiState.value.saving || pendingCommit != null) return
        val copy = document.deepCopy()
        change(copy)
        if (copy == document) return
        document = copy
        syncedText = syncedText?.takeIf { it == copy.toString() }
        _uiState.update {
            it.copy(
                document = copy,
                previewState = JourneyPreviewState.Stale,
                dirty = true,
                sync = if (it.sync == JourneySyncKind.Conflict) it.sync else JourneySyncKind.Waiting,
                error = null,
            )
        }
        scheduleSave()
    }

    private fun editStop(id: String, change: (JsonObject) -> Unit) = edit { document ->
        val stops = document.array("stops")
        val index = indexOfStop(stops, id)
        if (index < 0) return@edit
        change(stops[index].asJsonObject)
        document.add("stops", stops)
    }

    private fun updateExpense(stop: JsonObject, index: Int, change: (JsonObject) -> Unit) {
        val expenses = stop.array("expenses")
        if (index !in 0 until expenses.size()) return
        change(expenses[index].asJsonObject)
        stop.add("expenses", expenses)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SaveDebounceMs)
            saveJob = null
            persist()
        }
    }

    /** 把当前文档写到服务端草稿 */
    private suspend fun persist(): Int? = persistLock.withLock {
        val state = _uiState.value
        if (pendingCommit != null) return null
        val id = draftId ?: return null
        val doc = state.document ?: return null
        if (syncedText == doc.toString()) {
            _uiState.update { it.copy(sync = JourneySyncKind.Saved) }
            schedulePreview()
            return revision
        }
        _uiState.update { it.copy(sync = JourneySyncKind.Saving) }
        try {
            val receipt = withContext(Dispatchers.IO) {
                repo.putDraft(
                    id = id,
                    revision = revision,
                    document = doc,
                    journeyId = journeyId,
                    baseRevision = baseRevision,
                    composeDraftId = composeDraftId.takeIf { revision == 0 },
                    composeRevision = composeRevision.takeIf { revision == 0 },
                )
            }
            if (draftId != id) return null
            val next = requireNotNull(receipt.revision)
            revision = next
            syncedText = doc.toString()
            _uiState.update {
                it.copy(
                    sync = if (document == doc) JourneySyncKind.Saved else JourneySyncKind.Waiting,
                    syncMessage = null,
                    previewState = if (it.preview != null) JourneyPreviewState.Stale else it.previewState,
                )
            }
            schedulePreview()
            // 保存期间又有修改，继续把新内容写上去
            if (document != doc) scheduleSave()
            next
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            if (draftId != id) return null
            val conflict = error is ApiException && error.httpCode in 400 until 500
            _uiState.update {
                it.copy(
                    sync = if (conflict) JourneySyncKind.Conflict else JourneySyncKind.Offline,
                    syncMessage = failureText(error),
                )
            }
            if (!conflict) {
                saveJob?.cancel()
                saveJob = viewModelScope.launch {
                    delay(RetryMs)
                    if (_uiState.value.sync == JourneySyncKind.Offline) persist()
                }
            }
            null
        }
    }

    private fun schedulePreview() {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            delay(PreviewDebounceMs)
            loadPreview()
        }
    }

    private suspend fun loadPreview() {
        val state = _uiState.value
        val id = draftId ?: return
        if (state.document == null) return
        if (syncedText != state.document.toString()) {
            _uiState.update { it.copy(previewState = JourneyPreviewState.Stale) }
            return
        }
        _uiState.update { it.copy(previewState = JourneyPreviewState.Loading) }
        runCatching {
            withContext(Dispatchers.IO) { repo.preview(id, revision, state.visibility) }
        }
            .onSuccess { receipt ->
                if (draftId != id || state.document != document) return
                _uiState.update {
                    it.copy(preview = receipt, previewState = JourneyPreviewState.Ready)
                }
            }
            .onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                val stale = error is ApiException && error.httpCode == Conflicted
                _uiState.update {
                    it.copy(
                        previewState = if (stale) JourneyPreviewState.Stale else JourneyPreviewState.Error,
                    )
                }
            }
    }

    /** 保存三步：先取预览指纹，再同步草稿，最后带幂等编号提交 */
    private suspend fun commitNow(visibility: String): JourneyCommitReceipt {
        val id = draftId ?: throw ReviewError(text(R.string.journey_review_sync_failed))
        pendingCommit?.let { return submit(id, it) }
        // 用户此刻看到的预览指纹 必须在同步草稿与刷新预览之前读
        val shown = _uiState.value.preview
            ?.takeIf { it.visibility == visibility }
            ?.previewHash
        val revisionNow = persist() ?: throw ReviewError(text(R.string.journey_review_sync_failed))
        val preview = withContext(Dispatchers.IO) { repo.preview(id, revisionNow, visibility) }
        _uiState.update { it.copy(preview = preview, previewState = JourneyPreviewState.Ready) }
        val hash = preview.previewHash
            ?: throw ReviewError(text(R.string.journey_review_preview_missing))
        if (visibility == JourneyDoc.Public && shown != hash) {
            throw ReviewError(text(R.string.journey_review_preview_stale))
        }
        if (visibility == JourneyDoc.Public && (preview.counts?.conflict ?: 0) > 0) {
            throw ReviewError(text(R.string.journey_review_conflict_hint))
        }
        val attempt = PendingCommit(
            revisionNow,
            visibility,
            hash,
            requestId = UUID.randomUUID().toString(),
        )
        pendingCommit = attempt
        return submit(id, attempt)
    }

    private suspend fun submit(id: String, attempt: PendingCommit): JourneyCommitReceipt {
        try {
            return repo.commit(id, attempt.requestId, attempt.revision, attempt.visibility, attempt.previewHash)
                .also { pendingCommit = null }
        } catch (error: ApiException) {
            if (error.httpCode in 400 until 500) pendingCommit = null
            throw error
        }
    }

    private fun indexOfStop(stops: JsonArray, id: String): Int =
        (0 until stops.size()).firstOrNull { index ->
            runCatching { stops[index].asJsonObject.str("id") }.getOrNull() == id
        } ?: -1

    private fun removeStopFrom(document: JsonObject, id: String) {
        val stops = document.array("stops")
        val index = indexOfStop(stops, id)
        if (index < 0) return
        stops.remove(index)
        document.add("stops", stops)
    }

    private fun withoutId(source: JsonArray, id: String): JsonArray {
        val list = source.toMutableList()
        list.removeAll { runCatching { it.asString }.getOrNull() == id }
        return list.toElementArray()
    }

    private fun title(): String = text(R.string.journey_review_default_title)

    /** 失败原因：页面自判的错误直接显示 401 提示重新登录 409 用后端文案 5xx 说明可重试 */
    private fun failureText(error: Throwable): String = when {
        error is ReviewError -> error.message.orEmpty()
        error is ApiException && error.httpCode == Unauthorized -> text(R.string.journey_error_login)
        error is ApiException && !error.serverMessage.isNullOrBlank() -> error.serverMessage.orEmpty()
        error is ApiException && error.httpCode >= 500 -> text(R.string.journey_review_sync_failed)
        error is ApiException -> text(R.string.journey_error_failed, error.httpCode)
        else -> text(R.string.journey_error_network)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    private fun text(id: Int, argument: Int): String =
        getApplication<Application>().getString(id, argument)

    private data class PendingCommit(
        val revision: Int,
        val visibility: String,
        val previewHash: String,
        val requestId: String = "",
    )

    /** 页面自己判定的失败 文案已本地化 直接展示 */
    private class ReviewError(message: String) : IllegalStateException(message)
}

/** 标题、正文与站点字段的上限，与 web 表单一致 */
const val TitleLimit = 120
const val SummaryLimit = 5000
const val StopTextLimit = 2000
const val NameLimit = 160
const val CategoryLimit = 16
const val AmountLimit = 12
const val ExpenseNoteLimit = 100
const val ExpenseLimit = 30
const val StopLimit = 60
const val EntryPhotoLimit = 60
const val StopPhotoLimit = 12

private const val SaveDebounceMs = 900L
private const val PreviewDebounceMs = 300L
private const val RetryMs = 5000L
private const val Unauthorized = 401
private const val Conflicted = 409
