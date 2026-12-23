package cc.dinnerparty.compose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.api.model.PlaceDiary
import cc.dinnerparty.compose.data.cluster.MapClusterNode
import cc.dinnerparty.compose.data.cluster.ClusterClick
import cc.dinnerparty.compose.data.cluster.ClusterViewport
import cc.dinnerparty.compose.data.cluster.ClusterSnapshot
import cc.dinnerparty.compose.data.cluster.logicalZoom
import cc.dinnerparty.compose.data.model.MapBounds
import cc.dinnerparty.compose.data.repo.PlaceRepo
import cc.dinnerparty.compose.data.repo.MapClusterRepo
import cc.dinnerparty.compose.data.repo.MapTileRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 地图页状态。 */
data class MapUiState(
    val places: List<Place> = emptyList(),
    /** 当前视野里应该显示哪些节点，已按缩放级别聚合。 */
    val visibleNodes: List<MapClusterNode> = emptyList(),
    val clusterSnapshot: ClusterSnapshot? = null,
    val isLoading: Boolean = false,
    /** 错误文案，含后端给的中文提示。 */
    val errorMessage: String? = null,
    /** 被点开的地点，null 表示没有卡片。 */
    val selectedPlace: Place? = null,
    val clusterPlaces: List<Place>? = null,
    /** 卡片上拉详情里的相关日记，换地点就重置。 */
    val diaries: PlaceDiaryFeed = PlaceDiaryFeed(),
)

/**
 * 相关日记的加载状态。
 *
 * @param placeId 已加载或正在加载的地点，null 表示还没请求过
 * @param nextCursor 下一页游标，null 表示没有更多
 */
data class PlaceDiaryFeed(
    val placeId: Long? = null,
    val items: List<PlaceDiary> = emptyList(),
    val total: Int = 0,
    val nextCursor: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
)

/** 维护地图页的地点、聚合节点与选中状态。 */
class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val placeRepo = PlaceRepo()
    private val tileRepo = MapTileRepo(application.cacheDir)

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val clusterRepo = MapClusterRepo(tileRepo::update)
    private var viewport: ClusterViewport? = null
    private var loadJob: Job? = null
    private var logicalLevel: Int? = null
    private var detailJob: Job? = null
    private var diaryJob: Job? = null
    private var selectionId: Long? = null

    fun updateViewport(
        bounds: MapBounds,
        zoom: Float,
        mapMaxZoom: Int,
        clusterRadiusPx: Double,
    ) {
        val level = logicalZoom(zoom, logicalLevel, mapMaxZoom)
        logicalLevel = level
        val next = ClusterViewport(bounds, level.toFloat(), mapMaxZoom, clusterRadiusPx)
        if (next == viewport && loadJob?.isActive == true) return
        viewport = next
        publishNodes()
        loadPlaces(next)
    }

    fun selectPlace(placeId: Long) {
        val place = _uiState.value.places.first { it.id == placeId }
        check(place.aggregateZoom == null)
        _uiState.update {
            it.copy(selectedPlace = place, clusterPlaces = null, diaries = PlaceDiaryFeed())
        }
        openPlace(placeId)
    }

    /** 收起卡片。 */
    fun clearSelection() {
        selectionId = null
        detailJob?.cancel()
        diaryJob?.cancel()
        _uiState.update {
            it.copy(selectedPlace = null, clusterPlaces = null, diaries = PlaceDiaryFeed())
        }
    }

    fun openPlace(placeId: Long) {
        selectionId = placeId
        detailJob?.cancel()
        diaryJob?.cancel()
        _uiState.update { it.copy(diaries = PlaceDiaryFeed()) }
        detailJob = viewModelScope.launch {
            try {
                val place = placeRepo.getPlace(placeId)
                if (selectionId == placeId) {
                    _uiState.update { it.copy(selectedPlace = place, clusterPlaces = null) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(errorMessage = error.message) }
            }
        }
    }

    /** 卡片上拉后加载第一页相关日记，同一地点只加载一次。 */
    fun loadDiaries(placeId: Long) {
        if (selectionId != placeId) return
        val feed = _uiState.value.diaries
        if (feed.placeId == placeId && (feed.isLoading || feed.items.isNotEmpty() || feed.errorMessage != null)) return
        requestDiaries(placeId, cursor = null)
    }

    /** 点「查看全部」时接着上一页往后取。 */
    fun loadMoreDiaries() {
        val feed = _uiState.value.diaries
        val placeId = feed.placeId ?: return
        val cursor = feed.nextCursor ?: return
        if (feed.isLoading || feed.isLoadingMore) return
        requestDiaries(placeId, cursor)
    }

    /** 加载失败后重试第一页。 */
    fun retryDiaries() {
        val placeId = _uiState.value.diaries.placeId ?: return
        requestDiaries(placeId, cursor = null)
    }

    private fun requestDiaries(placeId: Long, cursor: String?) {
        diaryJob?.cancel()
        val more = cursor != null
        _uiState.update {
            it.copy(
                diaries = it.diaries.copy(
                    placeId = placeId,
                    items = if (more) it.diaries.items else emptyList(),
                    total = if (more) it.diaries.total else 0,
                    nextCursor = if (more) it.diaries.nextCursor else null,
                    isLoading = !more,
                    isLoadingMore = more,
                    errorMessage = null,
                )
            )
        }
        diaryJob = viewModelScope.launch {
            try {
                val page = placeRepo.getPlaceDiaries(
                    id = placeId,
                    limit = if (more) DiaryPageSize else DiaryPreviewSize,
                    cursor = cursor,
                )
                _uiState.update { state ->
                    if (state.diaries.placeId != placeId) return@update state
                    state.copy(
                        diaries = state.diaries.copy(
                            items = if (more) state.diaries.items + page.items else page.items,
                            total = page.total,
                            nextCursor = page.nextCursor,
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = null,
                        )
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                _uiState.update { state ->
                    if (state.diaries.placeId != placeId) return@update state
                    state.copy(
                        diaries = state.diaries.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = error.message,
                        )
                    )
                }
            }
        }
    }

    fun clusterClick(clusterId: Long, zoom: Float, maxZoom: Float): ClusterClick? {
        val action = clusterRepo.clusterClick(clusterId, zoom, maxZoom) ?: return null
        val members = (action as? ClusterClick.Members)?.places
        clearSelection()
        _uiState.update { it.copy(clusterPlaces = members) }
        return action
    }

    fun clearCluster() {
        _uiState.update { it.copy(clusterPlaces = null) }
    }

    fun selectMember(placeId: Long): Place? {
        val place = _uiState.value.clusterPlaces?.firstOrNull { it.id == placeId } ?: return null
        _uiState.update { it.copy(selectedPlace = place, clusterPlaces = null) }
        openPlace(placeId)
        return place
    }

    fun reload(place: Place) {
        tileRepo.patch(place)
        val current = viewport ?: return
        loadPlaces(current, force = true)
    }

    private fun loadPlaces(view: ClusterViewport, force: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val places = clusterRepo.update(view, force)
                _uiState.update {
                    it.copy(places = places, isLoading = false, errorMessage = clusterRepo.warning)
                }
                publishNodes()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(isLoading = false, errorMessage = error.message) }
            }
        }
    }

    private fun publishNodes() {
        val current = viewport ?: return
        val snapshot = clusterRepo.snapshot(current)
        _uiState.update { it.copy(visibleNodes = snapshot.nodes, clusterSnapshot = snapshot) }
    }
}

/** 卡片里首屏取几篇日记，与 web 一致 */
private const val DiaryPreviewSize = 3

/** 点「查看全部」后每页取几篇 */
private const val DiaryPageSize = 10
