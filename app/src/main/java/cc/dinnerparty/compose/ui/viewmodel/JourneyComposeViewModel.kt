package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.JourneyGenerateBody
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.api.model.JourneyPayload
import cc.dinnerparty.compose.api.model.JourneyVisibility
import cc.dinnerparty.compose.data.repo.JourneyRepo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

/** 一张待提交的日记图片，bytes 只在上传完成前保留 */
data class JourneyPhoto(
    val uri: Uri,
    val bytes: ByteArray? = null,
    val status: String = JourneyPhotoStatus.Uploading,
    val mediaId: String? = null,
    val key: UUID = UUID.randomUUID(),
)

/** 图片上传状态，与 web 的角标文案一一对应 */
object JourneyPhotoStatus {
    const val Uploading = "uploading"
    const val Uploaded = "uploaded"
    const val Failed = "failed"
}

/** 第一条阻止提交的原因，顺序与 web 一致 */
enum class JourneyBlocker {
    Empty,
    Uploading,
    DateRange,
}

/** 写日记页的草稿状态 */
data class JourneyComposeState(
    val mediaNotes: Map<String, Map<String, String>> = emptyMap(),
    val visibility: String = JourneyVisibility.Public,
    val text: String = "",
    val photos: List<JourneyPhoto> = emptyList(),
    val center: JourneyCenter? = null,
    val startDate: String = todayDate(),
    val endDate: String = todayDate(),
    val multiDay: Boolean = false,
    val saving: Boolean = false,
    val loadedId: String? = null,
    val jobId: String? = null,
    val askTextOnly: Boolean = false,
    val error: String? = null,
    /** 存草稿成功 由界面收尾（提示 + 返回） */
    val saved: Boolean = false,
) {
    /** 还没传完的张数 */
    val unfinished: Int
        get() = photos.count { it.status != JourneyPhotoStatus.Uploaded }

    val hasContent: Boolean
        get() = text.isNotBlank() || photos.isNotEmpty()

    /** 起止日期是否合法，结束日期不能早于开始日期 */
    val dateValid: Boolean
        get() = DatePattern.matches(startDate) && (!multiDay || endDate >= startDate)

    val blocker: JourneyBlocker?
        get() = when {
            !hasContent -> JourneyBlocker.Empty
            unfinished > 0 -> JourneyBlocker.Uploading
            !dateValid -> JourneyBlocker.DateRange
            else -> null
        }

    /** 已上传成功的图片 id，只把这些交给服务端 */
    fun payload(): JourneyPayload = JourneyPayload(
        text = text,
        mediaIds = photos.mapNotNull { it.mediaId },
        startDate = startDate,
        endDate = if (multiDay) endDate else startDate,
        center = center,
        mediaNotes = mediaNotes.filterKeys { it in photos.mapNotNull(JourneyPhoto::mediaId) },
        intendedVisibility = visibility,
    )
}

/**
 * 写日记的草稿、图片上传与保存。
 * 草稿 id 在本地生成，与 web 一致：新建时 revision 从 0 开始。
 */
class JourneyComposeViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = JourneyRepo()

    private var draftId = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(JourneyComposeState())
    val uiState: StateFlow<JourneyComposeState> = _uiState.asStateFlow()

    private var revision = 0
    private var attempt: JourneyGenerateBody? = null

    private var saveJob: Job? = null

    private val uploadLock = Mutex()

    /** 正文上限，与后端 text.slice(0, 12000) 一致 */
    fun setText(value: String) {
        _uiState.update { it.copy(text = value.take(TextLimit), error = null) }
    }

    /** 追加一张已压好的图片并开始上传 */
    fun addImage(uri: Uri, bytes: ByteArray) {
        if (_uiState.value.photos.any { it.uri == uri } || _uiState.value.photos.size >= PhotoLimit) return
        _uiState.update {
            it.copy(
                photos = it.photos + JourneyPhoto(uri = uri, bytes = bytes),
                error = null,
            )
        }
        upload(uri)
    }

    /** 上传失败后重试同一张 */
    fun retryImage(uri: Uri) {
        val photo = _uiState.value.photos.firstOrNull { it.uri == uri } ?: return
        if (photo.bytes == null) return
        updatePhoto(uri) { it.copy(status = JourneyPhotoStatus.Uploading) }
        upload(uri)
    }

    /** 移除一张图片，只解除引用 */
    fun removeImage(uri: Uri) {
        _uiState.update { current ->
            current.copy(photos = current.photos.filterNot { it.uri == uri })
        }
    }

    /** 调整图片顺序，offset 为 -1 前移、1 后移 */
    fun moveImage(index: Int, offset: Int) {
        val target = index + offset
        _uiState.update { current ->
            if (index !in current.photos.indices || target !in current.photos.indices) {
                current
            } else {
                val items = current.photos.toMutableList()
                val moved = items.removeAt(index)
                items.add(target, moved)
                current.copy(photos = items)
            }
        }
    }

    fun setCenter(value: JourneyCenter?) {
        _uiState.update { it.copy(center = value, error = null) }
    }

    /** 改开始日期时按 web 规则同步结束日期 */
    fun setStartDate(value: String) {
        _uiState.update { current ->
            val end = if (!current.multiDay || current.endDate.isEmpty() || current.endDate < value) {
                value
            } else {
                current.endDate
            }
            current.copy(startDate = value, endDate = end, error = null)
        }
    }

    fun setEndDate(value: String) {
        _uiState.update { it.copy(endDate = value, error = null) }
    }

    /** 关掉多日范围时结束日期回到开始日期 */
    fun setMultiDay(enabled: Boolean) {
        _uiState.update { current ->
            current.copy(
                multiDay = enabled,
                endDate = if (enabled) current.endDate else current.startDate,
                error = null,
            )
        }
    }

    /** 存草稿，成功后由界面提示并返回 */
    fun save(onSuccess: ((String, Int) -> Unit)? = null) {
        val state = _uiState.value
        if (state.blocker != null || state.saving) return
        saveJob?.cancel()
        _uiState.update { it.copy(saving = true, error = null) }
        saveJob = viewModelScope.launch {
            runCatching { repo.saveDraft(draftId, revision, state.payload()) }
                .onSuccess { saved ->
                    revision = saved
                    _uiState.update { it.copy(saving = false, saved = onSuccess == null) }
                    onSuccess?.invoke(draftId, revision)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(saving = false, error = failureText(error)) }
                }
        }
    }

    fun dismissTextOnly() {
        _uiState.update { it.copy(askTextOnly = false) }
    }

    fun generate(textOnly: Boolean = false) {
        val state = _uiState.value
        if (state.blocker != null || state.saving) return
        _uiState.update { it.copy(saving = true, askTextOnly = false, error = null) }
        val activeId = draftId
        saveJob = viewModelScope.launch {
            try {
                val caps = repo.capabilities()
                if (!caps.text) {
                    _uiState.update { it.copy(error = text(R.string.journey_ai_unavailable)) }
                    return@launch
                }
                if (state.photos.isNotEmpty() && !caps.vision && !textOnly) {
                    if (state.text.isBlank()) _uiState.update { it.copy(error = text(R.string.journey_ai_needs_text)) }
                    else _uiState.update { it.copy(askTextOnly = true) }
                    return@launch
                }
                revision = repo.saveDraft(draftId, revision, state.payload())
                val onlyText = textOnly || state.photos.isEmpty()
                val body = attempt?.takeIf { it.revision == revision && it.textOnly == onlyText }
                    ?: JourneyGenerateBody(revision, UUID.randomUUID().toString(), onlyText)
                attempt = body
                val job = repo.generate(draftId, body)
                _uiState.update { it.copy(jobId = job.id) }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                if (error is ApiException && error.httpCode in 400..499) attempt = null
                _uiState.update { it.copy(error = failureText(error)) }
            } finally {
                if (draftId == activeId) _uiState.update { it.copy(saving = false) }
            }
        }
    }

    suspend fun restore(id: String) {
        val receipt = repo.composeDraft(id)
        val payload = requireNotNull(receipt.payload)
        val version = requireNotNull(receipt.revision)
        reset()
        draftId = id
        revision = version
        val start = payload.startDate.ifBlank { todayDate() }
        val end = payload.endDate.ifBlank { start }
        _uiState.value = JourneyComposeState(
            loadedId = id,
            text = payload.text,
            center = payload.center,
            visibility = payload.intendedVisibility,
            mediaNotes = payload.mediaNotes.orEmpty(),
            startDate = start,
            endDate = end,
            multiDay = end != start,
            photos = payload.mediaIds.map { mediaId ->
                JourneyPhoto(Uri.fromParts("journey", mediaId, null), status = JourneyPhotoStatus.Uploaded, mediaId = mediaId)
            },
        )
    }

    /** 离开撰写页后重置，避免下次进入带回上次内容 */
    fun reset() {
        saveJob?.cancel()
        draftId = UUID.randomUUID().toString()
        revision = 0
        attempt = null
        _uiState.value = JourneyComposeState()
    }
    fun consumeSaved() {
        _uiState.update { it.copy(saved = false) }
    }

    /** 收起页面 未保存的内容仍留在状态里 */
    fun close() {
        saveJob?.cancel()
        _uiState.update { it.copy(saving = false, error = null) }
    }

    private fun upload(uri: Uri) {
        viewModelScope.launch {
            val entry = _uiState.value.photos.firstOrNull { it.uri == uri } ?: return@launch
            val bytes = entry.bytes ?: return@launch
            val mediaId = uploadLock.withLock { runCatching { repo.uploadImage(bytes) } }.getOrNull()
            if (_uiState.value.photos.none { it.key == entry.key }) return@launch
            updatePhoto(uri) { photo ->
                if (mediaId == null) {
                    photo.copy(status = JourneyPhotoStatus.Failed)
                } else {
                    photo.copy(status = JourneyPhotoStatus.Uploaded, mediaId = mediaId, bytes = null)
                }
            }
        }
    }

    private fun updatePhoto(uri: Uri, change: (JourneyPhoto) -> JourneyPhoto) {
        _uiState.update { current ->
            current.copy(photos = current.photos.map { if (it.uri == uri) change(it) else it })
        }
    }

    /** 失败原因：401 给重新登录，409 用后端冲突文案，410 说明草稿已关闭 */
    private fun failureText(error: Throwable): String = when {
        error is ApiException && error.httpCode == Unauthorized -> text(R.string.journey_error_login)
        error is ApiException && error.httpCode == Gone -> text(R.string.journey_error_closed)
        error is ApiException && !error.serverMessage.isNullOrBlank() -> error.serverMessage.orEmpty()
        error is ApiException -> text(R.string.journey_error_failed, error.httpCode)
        else -> text(R.string.journey_error_network)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    private fun text(id: Int, argument: Int): String =
        getApplication<Application>().getString(id, argument)
}

/** 当天的本地日期，格式 yyyy-MM-dd */
private fun todayDate(): String = LocalDate.now().toString()

private val DatePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")

/** 正文上限，与后端一致 */
private const val TextLimit = 12000

/** 图片张数上限，与后端一致 */
private const val PhotoLimit = 12

private const val Unauthorized = 401

private const val Gone = 410
