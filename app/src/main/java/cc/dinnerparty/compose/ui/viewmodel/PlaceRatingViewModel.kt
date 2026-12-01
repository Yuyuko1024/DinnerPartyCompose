package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.PlaceRatingState
import cc.dinnerparty.compose.data.repo.PlaceRatingRepo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 评价面板状态 */
data class PlaceRatingUiState(
    /** 正在看哪个地点 null 表示面板未打开 */
    val placeId: Long? = null,
    /** 最近一次读到的评价状态 */
    val data: PlaceRatingState? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    /** 首次加载失败的原因，有 data 时不再显示 */
    val error: String? = null,
    /** 一次性的结果提示 */
    val message: String? = null,
    /** 写操作成功后要刷新卡片的地点 */
    val changedPlaceId: Long? = null,
)

/** 评价面板的数据与操作 */
class PlaceRatingViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PlaceRatingRepo()

    private val _uiState = MutableStateFlow(PlaceRatingUiState())
    val uiState: StateFlow<PlaceRatingUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var saveJob: Job? = null

    /** 打开某个地点的评价 每次都重新读 */
    fun open(placeId: Long) {
        loadJob?.cancel()
        _uiState.value = PlaceRatingUiState(placeId = placeId, loading = true)
        loadJob = viewModelScope.launch {
            runCatching { repo.getState(placeId) }
                .onSuccess { state ->
                    _uiState.update { it.copy(loading = false, data = state, error = null) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(loading = false, error = error.message ?: text(R.string.rating_panel_load_generic))
                    }
                }
        }
    }

    /** 加载失败后重试 */
    fun retry() {
        _uiState.value.placeId?.let(::open)
    }

    /** 选一档 成功后就地更新面板 */
    fun rate(score: Int) {
        val placeId = _uiState.value.placeId ?: return
        if (_uiState.value.saving) return
        saveJob?.cancel()
        _uiState.update { it.copy(saving = true) }
        saveJob = viewModelScope.launch {
            runCatching { repo.rate(placeId, score) }
                .onSuccess { state ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            data = merge(old = it.data, new = state),
                            error = null,
                            message = text(R.string.rating_panel_saved, text(tierNameRes(score))),
                            changedPlaceId = placeId,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            message = text(R.string.rating_panel_save_failed, failureText(error)),
                        )
                    }
                    if ((error as? ApiException)?.httpCode == LimitExceeded) open(placeId)
                }
        }
    }

    /** 撤回我的评价 */
    fun withdraw() {
        val placeId = _uiState.value.placeId ?: return
        if (_uiState.value.saving) return
        saveJob?.cancel()
        _uiState.update { it.copy(saving = true) }
        saveJob = viewModelScope.launch {
            runCatching { repo.withdraw(placeId) }
                .onSuccess { state ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            data = merge(old = it.data, new = state),
                            error = null,
                            message = text(R.string.rating_panel_withdrawn),
                            changedPlaceId = placeId,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            saving = false,
                            message = text(R.string.rating_panel_save_failed, failureText(error)),
                        )
                    }
                }
        }
    }

    /** 提示已经显示过 */
    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    /** 卡片已经刷新过 */
    fun clearChanged() {
        _uiState.update { it.copy(changedPlaceId = null) }
    }

    /** 收起面板 */
    fun close() {
        loadJob?.cancel()
        saveJob?.cancel()
        _uiState.value = PlaceRatingUiState()
    }

    /** 失败原因优先用后端给的中文 */
    private fun failureText(error: Throwable): String =
        error.message ?: text(R.string.rating_panel_save_generic)

    /** 写回包字段可能不全 缺的沿用旧值 */
    private fun merge(old: PlaceRatingState?, new: PlaceRatingState): PlaceRatingState = when (old) {
        null -> new
        else -> new.copy(
            summary = new.summary ?: old.summary,
            quota = new.quota ?: old.quota,
        )
    }

    private fun tierNameRes(score: Int): Int = when (score.coerceIn(1, 4)) {
        RatingStrongYes -> R.string.rating_tier_strong_yes
        RatingAboveAverage -> R.string.rating_tier_above_average
        RatingBelowAverage -> R.string.rating_tier_below_average
        else -> R.string.rating_tier_strong_no
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)

    private fun text(id: Int, argument: String): String =
        getApplication<Application>().getString(id, argument)
}

/** 今日额度用尽 */
private const val LimitExceeded = 429

private const val RatingStrongYes = 4
private const val RatingAboveAverage = 3
private const val RatingBelowAverage = 2
