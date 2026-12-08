package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.api.model.PlaceComment
import cc.dinnerparty.compose.data.repo.CommentRepo
import cc.dinnerparty.compose.data.repo.PlaceRatingRepo
import cc.dinnerparty.compose.utils.CommentProblem
import cc.dinnerparty.compose.utils.CommentText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 评论面板状态 */
data class CommentUiState(
    /** 正在给哪个地点写评论 null 表示面板未打开 */
    val placeId: Long? = null,
    val placeName: String = "",
    val content: String = "",
    /** 表单里选中的档位 */
    val score: Int? = null,
    /** 我自己已有的评价，提交时相同就不再走评价接口 */
    val myScore: Int? = null,
    /** 正在读我已有的评价 */
    val scoreLoading: Boolean = false,
    /** 我已有的评论，有值时底部给删除按钮 */
    val commentId: Long? = null,
    val commentStatus: String? = null,
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val error: String? = null,
    /** 一次性的结果提示 */
    val message: String? = null,
    /** 提交或删除成功后要刷新的地点 */
    val changedPlaceId: Long? = null,
) {

    val busy: Boolean get() = saving || deleting

    /** 字数（与后端同一口径） */
    val length: Int get() = CommentText.length(content)

    /** 能不能提交：要有评价档位，内容不为空 */
    val canSubmit: Boolean
        get() = placeId != null &&
            !busy &&
            !scoreLoading &&
            score != null &&
            CommentText.normalize(content).isNotEmpty()
}

/** 评论面板的数据与操作 */
class CommentViewModel(application: Application) : AndroidViewModel(application) {

    private val commentRepo = CommentRepo()
    private val ratingRepo = PlaceRatingRepo()

    private val _uiState = MutableStateFlow(CommentUiState())
    val uiState: StateFlow<CommentUiState> = _uiState.asStateFlow()

    private var scoreJob: Job? = null
    private var saveJob: Job? = null

    /**
     * 打开某个地点的评论表单：预填我已有的评论与评价（与 web 一致）。
     * 评价从评价接口读，读不到也允许自己选。
     */
    fun open(place: Place) {
        val placeId = place.id ?: return
        scoreJob?.cancel()
        saveJob?.cancel()
        val mine = place.comments?.firstOrNull { it.mine }
        _uiState.value = CommentUiState(
            placeId = placeId,
            placeName = place.name.orEmpty(),
            content = mine?.content.orEmpty(),
            commentId = mine?.id,
            commentStatus = mine?.status,
            scoreLoading = true,
        )
        scoreJob = viewModelScope.launch {
            runCatching { ratingRepo.getState(placeId) }
                .onSuccess { state ->
                    val score = state.mine?.score?.takeIf { it in MinScore..MaxScore }
                    _uiState.update { it.copy(scoreLoading = false, myScore = score, score = score) }
                }
                .onFailure {
                    _uiState.update { it.copy(scoreLoading = false) }
                }
        }
    }

    fun setContent(value: String) {
        _uiState.update { it.copy(content = value, error = null) }
    }

    fun setScore(score: Int) {
        _uiState.update { it.copy(score = score.coerceIn(MinScore, MaxScore), error = null) }
    }

    /**
     * 提交：评价有变化先走评价接口，再提交评论（与 web `usePlaceCommentForm.submit` 同序）。
     * 评论先经初筛，公开前只有自己看得到。
     */
    fun submit() {
        val state = _uiState.value
        val placeId = state.placeId ?: return
        if (state.busy) return
        val content = CommentText.normalize(state.content)
        when (CommentText.problem(content)) {
            CommentProblem.TooShort -> {
                _uiState.update { it.copy(error = text(R.string.comment_error_short, CommentText.MinLength)) }
                return
            }
            CommentProblem.TooLong -> {
                _uiState.update { it.copy(error = text(R.string.comment_error_long, CommentText.MaxLength)) }
                return
            }
            null -> Unit
        }
        val score = state.score
        if (score == null) {
            _uiState.update { it.copy(error = text(R.string.comment_error_rating)) }
            return
        }
        saveJob?.cancel()
        _uiState.update { it.copy(saving = true, error = null) }
        saveJob = viewModelScope.launch {
            if (score != state.myScore) {
                val rated = runCatching { ratingRepo.rate(placeId, score) }
                if (rated.isFailure) {
                    _uiState.update {
                        it.copy(
                            saving = false,
                            error = text(R.string.comment_error_failed, failureText(rated.exceptionOrNull())),
                        )
                    }
                    return@launch
                }
                _uiState.update { it.copy(myScore = score) }
            }
            runCatching { commentRepo.submit(placeId, content) }
                .onSuccess { receipt ->
                    val visible = receipt.comment?.status == PlaceComment.StatusVisible
                    _uiState.update {
                        it.copy(
                            saving = false,
                            error = null,
                            message = text(
                                if (visible) R.string.comment_published else R.string.comment_submitted
                            ),
                            changedPlaceId = placeId,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            error = text(R.string.comment_error_failed, failureText(error)),
                        )
                    }
                }
        }
    }

    /** 删除我自己的评论 */
    fun delete() {
        val state = _uiState.value
        val commentId = state.commentId ?: return
        if (state.busy) return
        saveJob?.cancel()
        _uiState.update { it.copy(deleting = true, error = null) }
        saveJob = viewModelScope.launch {
            runCatching { commentRepo.delete(commentId) }
                .onSuccess {
                    val placeId = state.placeId
                    _uiState.update {
                        it.copy(
                            deleting = false,
                            message = text(R.string.comment_deleted),
                            changedPlaceId = placeId,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            deleting = false,
                            error = text(R.string.comment_error_delete, failureText(error)),
                        )
                    }
                }
        }
    }

    /** 提示已经显示过 */
    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    /** 地点已经刷新过 */
    fun clearChanged() {
        _uiState.update { it.copy(changedPlaceId = null) }
    }

    /** 收起面板 */
    fun close() {
        scoreJob?.cancel()
        saveJob?.cancel()
        _uiState.value = CommentUiState()
    }

    /**
     * 失败原因优先用后端给的中文提示。
     * 解析/网络这类异常不把 Java 异常原文抛给用户，只给「请稍后重试」。
     */
    private fun failureText(error: Throwable?): String = when (error) {
        is ApiException -> error.message ?: text(R.string.comment_error_generic)
        else -> text(R.string.comment_error_generic)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    private fun text(id: Int, argument: String): String =
        getApplication<Application>().getString(id, argument)

    private fun text(id: Int, argument: Int): String =
        getApplication<Application>().getString(id, argument)
}

/** 评价档位是 1~4 */
private const val MinScore = 1
private const val MaxScore = 4
