package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.data.repo.FeedbackRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 一张待提交的反馈图片：uri 只用于界面缩略图，bytes 是要提交的 jpeg。 */
data class FeedbackImage(
    val uri: Uri,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean = this === other || (other is FeedbackImage && other.uri == uri)
    override fun hashCode(): Int = uri.hashCode()
}

/** 意见反馈面板状态 */
data class FeedbackUiState(
    /** 反馈类型，取值见 FeedbackTypes，空表示还没选 */
    val type: String = "",
    val content: String = "",
    val images: List<FeedbackImage> = emptyList(),
    /** 从入口预填的那段文字 只剩预填没补充内容时不能提交（同 web） */
    val prefill: String = "",
    val submitting: Boolean = false,
    /** 提交失败的原因 */
    val error: String? = null,
    /** 提交成功 由界面收尾（提示 + 收起） */
    val submitted: Boolean = false,
) {
    val canSubmit: Boolean
        get() = type.isNotEmpty() &&
            content.trim().isNotEmpty() &&
            content.trim() != prefill &&
            !submitting &&
            images.size <= FeedbackImageLimit
}

internal class FeedbackDrafts {
    private var owner: String? = null
    private var reporting = false
    private var other = FeedbackUiState()

    fun open(userId: String?, prefill: String, current: FeedbackUiState): FeedbackUiState {
        val report = prefill.isNotBlank()
        val saved = when {
            owner != userId -> {
                owner = userId
                other = FeedbackUiState()
                FeedbackUiState()
            }
            reporting != report -> other.also { other = current }
            else -> current
        }
        reporting = report
        if (report && saved.prefill != prefill.trim()) {
            return FeedbackUiState(type = FeedbackTypes.Report, content = prefill, prefill = prefill.trim())
        }
        return saved.copy(submitting = false, error = null, submitted = false)
    }
}

/**
 * 意见反馈的数据与操作。
 * 草稿在关闭后保留（与 web 一致），只有提交成功才清空。
 */
class FeedbackViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FeedbackRepo()

    private val _uiState = MutableStateFlow(FeedbackUiState())
    val uiState: StateFlow<FeedbackUiState> = _uiState.asStateFlow()

    private var submitJob: Job? = null
    private val drafts = FeedbackDrafts()

    /** 打开面板 同一份预填再打开时保留用户补的内容 */
    fun open(userId: String?, prefill: String = "") {
        submitJob?.cancel()
        _uiState.value = drafts.open(userId, prefill, _uiState.value)
    }

    /** 切换反馈类型 */
    fun setType(value: String) {
        _uiState.update { it.copy(type = value, error = null) }
    }

    /** 反馈内容 最多 2000 字（后端上限） */
    fun setContent(value: String) {
        _uiState.update { it.copy(content = value.take(FeedbackContentLimit), error = null) }
    }

    /** 追加一张已压缩好的图片 */
    fun addImage(uri: Uri, bytes: ByteArray) {
        _uiState.update { current ->
            if (current.images.size >= FeedbackImageLimit) {
                current
            } else {
                current.copy(images = current.images + FeedbackImage(uri, bytes), error = null)
            }
        }
    }

    /** 移除一张图片 */
    fun removeImage(uri: Uri) {
        _uiState.update { current ->
            current.copy(images = current.images.filterNot { it.uri == uri })
        }
    }

    /** 提交 成功后由界面提示并收起 */
    fun submit() {
        val state = _uiState.value
        if (!state.canSubmit) return
        submitJob?.cancel()
        _uiState.update { it.copy(submitting = true, error = null) }
        submitJob = viewModelScope.launch {
            runCatching { repo.submit(state.type, state.content.trim(), state.images.map { it.bytes }) }
                .onSuccess {
                    _uiState.value = FeedbackUiState(submitted = true)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _uiState.update { it.copy(submitting = false, error = failureText(error)) }
                }
        }
    }

    /** 成功提示已经显示过 */
    fun consumeSubmitted() {
        _uiState.update { it.copy(submitted = false) }
    }

    /** 收起面板 保留草稿 */
    fun close() {
        submitJob?.cancel()
        _uiState.update { it.copy(submitting = false, error = null) }
    }

    /** 失败原因：401 给重新登录，其余优先用后端文案 */
    private fun failureText(error: Throwable): String = when {
        error is ApiException && error.httpCode == Unauthorized -> text(R.string.feedback_error_login)
        error is ApiException && !error.serverMessage.isNullOrBlank() -> error.serverMessage.orEmpty()
        error is ApiException -> text(R.string.feedback_error_failed, error.httpCode)
        else -> text(R.string.feedback_error_network)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    private fun text(id: Int, argument: Int): String =
        getApplication<Application>().getString(id, argument)
}

/** 反馈类型，与后端 `FEEDBACK_TYPES` 和 web `feedbackTypes.js` 一致 */
object FeedbackTypes {
    const val Bug = "bug"
    const val Suggestion = "suggestion"
    const val Report = "report"
    const val Account = "account"
    const val Other = "other"

    /** 下拉里的顺序 与 web 相同 */
    val All = listOf(Bug, Suggestion, Report, Account, Other)
}

/** 内容字数上限，与后端 `LIMITS.contentLength` 一致 */
private const val FeedbackContentLimit = 2000

/** 图片张数上限，与后端 `LIMITS.images` 一致 */
private const val FeedbackImageLimit = 4

private const val Unauthorized = 401
