package cc.dinnerparty.compose.ui.view

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.AdminPermission
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.api.model.JourneyCenterSources
import cc.dinnerparty.compose.api.model.hasPermission
import cc.dinnerparty.compose.data.cluster.ClusterClick
import cc.dinnerparty.compose.data.cluster.MapClusterNode
import cc.dinnerparty.compose.data.model.GeoPoint
import cc.dinnerparty.compose.data.model.MapBounds
import cc.dinnerparty.compose.data.model.canManage
import cc.dinnerparty.compose.ui.adaptive.LocalIsTablet
import cc.dinnerparty.compose.ui.adaptive.WindowSizeClass
import cc.dinnerparty.compose.ui.adaptive.currentWindowSizeClass
import cc.dinnerparty.compose.ui.nav.AppNavHost
import cc.dinnerparty.compose.ui.nav.AppPageData
import cc.dinnerparty.compose.ui.nav.AppPageOps
import cc.dinnerparty.compose.ui.nav.AppRoutes
import cc.dinnerparty.compose.ui.view.screen.AvatarPageOps
import cc.dinnerparty.compose.ui.view.screen.AvatarPageUi
import cc.dinnerparty.compose.ui.view.screen.MapMotion
import cc.dinnerparty.compose.ui.view.screen.MapSettingsPageOps
import cc.dinnerparty.compose.ui.view.screen.MapSettingsPageUi
import cc.dinnerparty.compose.ui.view.screen.PasswordPageOps
import cc.dinnerparty.compose.ui.view.screen.ProfileEditOps
import cc.dinnerparty.compose.ui.view.screen.ProfilePageOps
import cc.dinnerparty.compose.ui.view.screen.ProfilePageUi
import cc.dinnerparty.compose.ui.view.screen.SettingsPageOps
import cc.dinnerparty.compose.ui.view.screen.SettingsPageUi
import cc.dinnerparty.compose.ui.view.screen.SkinPageOps
import cc.dinnerparty.compose.ui.view.screen.ThemePageOps
import cc.dinnerparty.compose.ui.view.screen.ThemeSwitch
import cc.dinnerparty.compose.ui.view.screen.ThemePageUi
import cc.dinnerparty.compose.ui.view.screen.UsernamePageOps
import cc.dinnerparty.compose.ui.view.screen.UsernamePageUi
import cc.dinnerparty.compose.ui.view.content.AccountOps
import cc.dinnerparty.compose.ui.view.content.AlongRouteOps
import cc.dinnerparty.compose.ui.view.content.FavoritesOps
import cc.dinnerparty.compose.ui.view.content.JourneyEntryOps
import cc.dinnerparty.compose.ui.view.screen.JourneyCalendarActions
import cc.dinnerparty.compose.ui.view.screen.JourneyMapMode
import cc.dinnerparty.compose.ui.view.screen.JourneyMapLayer
import cc.dinnerparty.compose.ui.view.screen.JourneyComposeEvents
import cc.dinnerparty.compose.ui.view.screen.JourneyComposeUi
import cc.dinnerparty.compose.ui.view.screen.JourneyReviewEvents
import cc.dinnerparty.compose.ui.view.screen.JourneyReviewUi
import cc.dinnerparty.compose.ui.viewmodel.JourneyComposeViewModel
import cc.dinnerparty.compose.ui.viewmodel.JourneyReviewSeed
import cc.dinnerparty.compose.ui.viewmodel.JourneyReviewViewModel
import com.google.gson.JsonObject
import cc.dinnerparty.compose.ui.view.content.FeedbackEvents
import cc.dinnerparty.compose.ui.view.content.FeedbackUi
import cc.dinnerparty.compose.ui.view.content.CheckInDialog
import cc.dinnerparty.compose.ui.view.content.CommentEvents
import cc.dinnerparty.compose.ui.view.content.CommentUi
import cc.dinnerparty.compose.ui.view.component.AmapView
import cc.dinnerparty.compose.ui.view.component.LocalLiquidGlass
import cc.dinnerparty.compose.ui.view.component.LocalMapHaze
import cc.dinnerparty.compose.ui.view.component.LocalMotion
import cc.dinnerparty.compose.ui.view.component.MapEndpoint
import cc.dinnerparty.compose.ui.view.component.MapRoute
import cc.dinnerparty.compose.ui.view.content.FavoriteMark
import cc.dinnerparty.compose.ui.view.content.PlaceCardActions
import cc.dinnerparty.compose.ui.view.content.PlaceCardFlags
import cc.dinnerparty.compose.ui.view.content.PlaceCardOps
import cc.dinnerparty.compose.ui.view.content.PlaceDetailsOps
import cc.dinnerparty.compose.ui.view.content.PlaceMenuOps
import cc.dinnerparty.compose.ui.view.content.PlaceRatingOps
import cc.dinnerparty.compose.ui.view.content.PlacePanelActions
import cc.dinnerparty.compose.ui.view.content.PlaceFormEvents
import cc.dinnerparty.compose.ui.view.content.PlaceFormUi
import cc.dinnerparty.compose.ui.view.content.UserPlacesOps
import cc.dinnerparty.compose.ui.view.component.SearchPoi
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.ui.view.component.rememberDismiss
import cc.dinnerparty.compose.ui.view.component.rememberSearch
import cc.dinnerparty.compose.ui.view.component.toMapMarker
import cc.dinnerparty.compose.ui.viewmodel.AuthViewModel
import cc.dinnerparty.compose.ui.viewmodel.AlongRouteStep
import cc.dinnerparty.compose.ui.viewmodel.AlongRouteViewModel
import cc.dinnerparty.compose.ui.viewmodel.FavoritesViewModel
import cc.dinnerparty.compose.ui.viewmodel.MapViewModel
import cc.dinnerparty.compose.ui.viewmodel.PlaceFormViewModel
import cc.dinnerparty.compose.ui.viewmodel.FeedbackViewModel
import cc.dinnerparty.compose.ui.viewmodel.CommentViewModel
import cc.dinnerparty.compose.ui.viewmodel.PlaceRatingViewModel
import cc.dinnerparty.compose.ui.viewmodel.ProfileViewModel
import cc.dinnerparty.compose.ui.viewmodel.SearchViewModel
import cc.dinnerparty.compose.ui.viewmodel.SettingsViewModel
import cc.dinnerparty.compose.ui.viewmodel.UserPlacesViewModel
import cc.dinnerparty.compose.utils.LocationClient
import cc.dinnerparty.compose.utils.LocationFailure
import cc.dinnerparty.compose.utils.MapNavigation
import cc.dinnerparty.compose.utils.LocationResult
import cc.dinnerparty.compose.utils.PermissionResult
import cc.dinnerparty.compose.utils.isGranted
import cc.dinnerparty.compose.utils.openAppSettings
import cc.dinnerparty.compose.utils.rememberPermissionLauncher
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.ceil
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * 地图主页。
 */
@UnstableSaltUiApi
@Composable
fun MainView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val viewModel: MapViewModel = viewModel()
    val authViewModel: AuthViewModel = viewModel()
    val searchViewModel: SearchViewModel = viewModel()
    val formViewModel: PlaceFormViewModel = viewModel()
    val profileViewModel: ProfileViewModel = viewModel()
    val userPlacesViewModel: UserPlacesViewModel = viewModel()
    val favoritesViewModel: FavoritesViewModel = viewModel()
    val alongRouteViewModel: AlongRouteViewModel = viewModel()
    val ratingViewModel: PlaceRatingViewModel = viewModel()
    val feedbackViewModel: FeedbackViewModel = viewModel()
    val commentViewModel: CommentViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by formViewModel.uiState.collectAsStateWithLifecycle()
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val userPlacesState by userPlacesViewModel.uiState.collectAsStateWithLifecycle()
    val favoritesState by favoritesViewModel.uiState.collectAsStateWithLifecycle()
    val favoriteIds by favoritesViewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoriteMessage by favoritesViewModel.message.collectAsStateWithLifecycle()
    val alongRouteState by alongRouteViewModel.uiState.collectAsStateWithLifecycle()
    val ratingState by ratingViewModel.uiState.collectAsStateWithLifecycle()
    val feedbackState by feedbackViewModel.uiState.collectAsStateWithLifecycle()
    val commentState by commentViewModel.uiState.collectAsStateWithLifecycle()
    val searchBinding = rememberSearch(searchViewModel)
    val dismiss = rememberDismiss()
    var showLocationPermissionGuide by remember { mutableStateOf(false) }

    // 待二次确认的账号操作
    var pendingAccountAction by remember { mutableStateOf<AccountAction?>(null) }

    // 地图对象
    var amap by remember { mutableStateOf<AMap?>(null) }

    // 高德检索命中点 动画结束后单独标注
    var searchPoi by remember { mutableStateOf<SearchPoi?>(null) }

    // 高德检索命中点对应的卡片数据 未收录于站内
    var amapPlace by remember { mutableStateOf<Place?>(null) }

    // 当前设备定位到的位置。
    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var locating by remember { mutableStateOf(false) }

    // 从其他页面点开的地点 详情到位后再移地图
    var focusPlaceId by remember { mutableStateOf<Long?>(null) }

    // 当前显示的浮层
    val overlay = rememberMapOverlayManager()

    val journeyMap = remember {
        JourneyMapMode(
            openPlace = { id ->
                amapPlace = null
                searchPoi = null
                focusPlaceId = id
                viewModel.openPlace(id)
                overlay.show(MapOverlay.Place)
            },
            leave = {
                overlay.hide()
                amapPlace = null
                searchPoi = null
                focusPlaceId = null
                viewModel.clearSelection()
            },
        )
    }

    // 全屏页面导航
    val nav = rememberNavController()

    // 页面提示
    val toast: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let(toast)
    }

    // 顺路吃的规划或检索失败也叫一声
    LaunchedEffect(alongRouteState.error) {
        alongRouteState.error?.let(toast)
    }

    LaunchedEffect(profileState.message) {
        profileState.message?.let { message ->
            toast(message)
            profileViewModel.clearMessage()
        }
    }

    // 登录状态变了就重读我收藏了哪些地点
    LaunchedEffect(authState.session?.user?.id) {
        if (authState.session == null) {
            favoritesViewModel.clearFavoriteIds()
        } else {
            favoritesViewModel.loadFavoriteIds()
        }
    }

    LaunchedEffect(favoriteMessage) {
        favoriteMessage?.let { message ->
            toast(message)
            favoritesViewModel.clearMessage()
        }
    }

    // 评价结果提示与卡片上的分数刷新
    LaunchedEffect(ratingState.message) {
        ratingState.message?.let { message ->
            toast(message)
            ratingViewModel.clearMessage()
        }
    }

    LaunchedEffect(ratingState.changedPlaceId) {
        val placeId = ratingState.changedPlaceId ?: return@LaunchedEffect
        if (uiState.selectedPlace?.id == placeId) viewModel.openPlace(placeId)
        ratingViewModel.clearChanged()
    }

    // 评论提交或删除后收起面板，并重拉地点（评论与评价数都变了）
    LaunchedEffect(commentState.message) {
        commentState.message?.let { message ->
            toast(message)
            commentViewModel.clearMessage()
            commentViewModel.close()
            overlay.popIfTop(MapOverlay.Comment)
        }
    }

    LaunchedEffect(commentState.changedPlaceId) {
        val placeId = commentState.changedPlaceId ?: return@LaunchedEffect
        if (uiState.selectedPlace?.id == placeId) viewModel.openPlace(placeId)
        if (ratingState.placeId == placeId) ratingViewModel.open(placeId)
        commentViewModel.clearChanged()
    }

    // 皮肤兑换尚未开放
    val skinLater = context.getString(R.string.skin_redeem_later)

    // 地图视角已保存
    val mapSaved = context.getString(R.string.map_saved)

    // 主题与玻璃设置
    val settingsVm: SettingsViewModel = viewModel()
    val settingsState by settingsVm.uiState.collectAsStateWithLifecycle()
    val liquidGlass = settingsState.liquidGlass

    // 地图就绪后按已保存的视角定位一次
    LaunchedEffect(amap) {
        val map = amap ?: return@LaunchedEffect
        val camera = settingsVm.mapCamera()
        map.moveCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(camera.latitude, camera.longitude),
                camera.zoom,
            )
        )
    }

    // 统一的打开地点入口 住民主页与本地点列表共用
    val openPlace: (Long) -> Unit = { placeId ->
        overlay.hide()
        if (nav.currentDestination?.route != AppRoutes.Map) nav.popBackStack()
        amapPlace = null
        searchPoi = null
        focusPlaceId = placeId
        viewModel.openPlace(placeId)
        overlay.show(MapOverlay.Place)
    }

    // 从顺路吃结果点开地点 卡片关掉后回到结果
    var backToAlongRoute by remember { mutableStateOf(false) }

    val openAlongRoutePlace: (Long) -> Unit = { placeId ->
        amapPlace = null
        searchPoi = null
        focusPlaceId = placeId
        viewModel.openPlace(placeId)
        backToAlongRoute = true
        overlay.show(MapOverlay.Place)
    }

    // 顺路吃里点地图或高德 POI 取点
    val pickAlongRoutePoint: (LatLng, String?) -> Unit = { position, name ->
        val label = name?.takeIf { it.isNotBlank() } ?: coordinateText(position)
        alongRouteViewModel.pickAt(GeoPoint(position.latitude, position.longitude), label)
    }

    val alongRouteOps = AlongRouteOps(
        onPick = alongRouteViewModel::pick,
        onCancelPick = alongRouteViewModel::cancelPick,
        onEdit = alongRouteViewModel::edit,
        onStopEdit = alongRouteViewModel::stopEdit,
        onInput = alongRouteViewModel::setInput,
        onTip = alongRouteViewModel::chooseTip,
        onNext = alongRouteViewModel::next,
        onBack = alongRouteViewModel::back,
        onMode = alongRouteViewModel::setMode,
        onQuery = alongRouteViewModel::setQuery,
        onTagInput = alongRouteViewModel::setTagInput,
        onToggleCategory = alongRouteViewModel::toggleCategory,
        onCorridor = alongRouteViewModel::setCorridor,
        onPlan = alongRouteViewModel::plan,
        onChooseRoute = alongRouteViewModel::choose,
        onOpenPlace = openAlongRoutePlace,
        onRetry = alongRouteViewModel::retry,
    )

    // 底栏与悬浮钮的顺路吃开关
    val toggleAlongRoute: () -> Unit = {
        if (overlay.current == MapOverlay.AlongRoute) {
            alongRouteViewModel.close()
            overlay.hide()
        } else {
            backToAlongRoute = false
            alongRouteViewModel.open()
            overlay.show(MapOverlay.AlongRoute)
        }
    }

    // 地点卡片关掉后回到顺路吃结果
    LaunchedEffect(overlay.current) {
        if (overlay.current == null && backToAlongRoute) {
            backToAlongRoute = false
            overlay.show(MapOverlay.AlongRoute)
        }
    }

    // 规划出路线后把视野套到所选方案上
    LaunchedEffect(alongRouteState.routes, alongRouteState.chosenRoute, amap) {
        val routes = alongRouteState.routes
        if (routes.isEmpty()) return@LaunchedEffect
        val map = amap ?: return@LaunchedEffect
        val chosen = alongRouteState.chosenRoute
        val route = if (chosen != null && chosen in routes.indices) {
            routes[chosen]
        } else {
            routes.first()
        }
        if (route.points.size < MinRouteFitPoints) return@LaunchedEffect
        val builder = LatLngBounds.builder()
        route.points.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        map.animateCamera(
            CameraUpdateFactory.newLatLngBounds(builder.build(), AlongRouteFitPad),
            AlongRouteFitDurationMs,
            null,
        )
    }

    // 全屏页面的操作
    val pageOps = remember {
        AppPageOps(
            onShowPlace = openPlace,
            settings = SettingsPageOps(
                onBack = { nav.popBackStack() },
                onAvatar = { nav.navigate(AppRoutes.Avatar) { launchSingleTop = true } },
                onUsername = { nav.navigate(AppRoutes.Username) { launchSingleTop = true } },
                onPassword = { nav.navigate(AppRoutes.Password) { launchSingleTop = true } },
                onTheme = { nav.navigate(AppRoutes.Theme) { launchSingleTop = true } },
                onSkin = { nav.navigate(AppRoutes.Skin) { launchSingleTop = true } },
                onMap = { nav.navigate(AppRoutes.MapSettings) { launchSingleTop = true } },
                onLogoutAll = { pendingAccountAction = AccountAction.LOGOUT_ALL },
                onDelete = { pendingAccountAction = AccountAction.DELETE_ACCOUNT },
            ),
            avatar = AvatarPageOps(
                onBack = { nav.popBackStack() },
                onMessage = toast,
                onSave = { bytes -> authViewModel.uploadAvatar(bytes) },
            ),
            username = UsernamePageOps(
                onBack = { nav.popBackStack() },
                onMessage = toast,
                onSave = { name -> authViewModel.updateUsername(name) },
            ),
            password = PasswordPageOps(
                onBack = { nav.popBackStack() },
                onMessage = toast,
                onSave = { current, next -> authViewModel.updatePassword(current, next) },
            ),
            profile = ProfilePageOps(
                onBack = { nav.popBackStack() },
                onRetry = profileViewModel::retry,
                onOpenPlace = openPlace,
                edit = ProfileEditOps(
                    onTaste = profileViewModel::saveTasteLevel,
                    onWidgets = profileViewModel::saveHiddenWidgets,
                    onVisibility = profileViewModel::saveVisibility,
                ),
            ),
            theme = ThemePageOps(
                onBack = { nav.popBackStack() },
                onSwitch = { which, enabled ->
                    when (which) {
                        ThemeSwitch.Dark -> settingsVm.setDarkTheme(enabled)
                        ThemeSwitch.FollowSystem -> settingsVm.setFollowSystem(enabled)
                        ThemeSwitch.Glass -> settingsVm.setGlass(enabled)
                    }
                },
                onPrimary = settingsVm::setPrimary,
                onSecondary = settingsVm::setSecondary,
            ),
            skin = SkinPageOps(
                onBack = { nav.popBackStack() },
                onRedeem = { toast(skinLater) },
            ),
            mapSettings = MapSettingsPageOps(
                onBack = { nav.popBackStack() },
                onSave = { camera ->
                    settingsVm.setMapView(camera)
                    toast(mapSaved)
                },
                onSwitch = { which, enabled ->
                    when (which) {
                        MapMotion.Cluster -> settingsVm.setClusterMotion(enabled)
                        MapMotion.Overlay -> settingsVm.setOverlayMotion(enabled)
                    }
                },
            ),
        )
    }

    // 浮层玻璃的采样源，取自地图
    val haze = rememberHazeState()

    // 主页点开地点后 详情到位再移地图
    LaunchedEffect(focusPlaceId, uiState.selectedPlace, amap) {
        val id = focusPlaceId ?: return@LaunchedEffect
        val map = amap ?: return@LaunchedEffect
        val place = uiState.selectedPlace ?: return@LaunchedEffect
        if (place.id != id) return@LaunchedEffect
        focusPlaceId = null
        val latitude = place.latitude ?: return@LaunchedEffect
        val longitude = place.longitude ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newLatLng(LatLng(latitude, longitude)),
            MarkerCenterDurationMs,
            null,
        )
    }

    // 筛选生效后把视野套到自己的地点上
    LaunchedEffect(userPlacesState.ready, userPlacesState.places, amap) {
        if (!userPlacesState.ready) return@LaunchedEffect
        val map = amap ?: return@LaunchedEffect
        val points = userPlacesState.places.orEmpty().mapNotNull { place ->
            val latitude = place.latitude ?: return@mapNotNull null
            val longitude = place.longitude ?: return@mapNotNull null
            LatLng(latitude, longitude)
        }
        if (points.isEmpty()) return@LaunchedEffect
        if (points.size == 1) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(points.first(), UserPlacesZoom),
                UserPlacesFitDurationMs,
                null,
            )
        } else {
            val builder = LatLngBounds.builder()
            points.forEach { builder.include(it) }
            map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(builder.build(), UserPlacesFitPad),
                UserPlacesFitDurationMs,
                null,
            )
        }
    }

    // 添加模式 此时点地图或高德 POI 取点
    var addMode by remember { mutableStateOf(false) }

    // 退出添加模式并清掉取点预览
    val stopAdd: () -> Unit = {
        addMode = false
        searchPoi = null
    }

    // 以拾取到的位置打开新建表单
    val startCreate: (LatLng, String, String) -> Unit = { position, name, address ->
        amapPlace = null
        viewModel.clearSelection()
        searchPoi = SearchPoi(position, context.getString(R.string.place_form_pin))
        formViewModel.openCreate(position.latitude, position.longitude, name, address)
        addMode = true
        overlay.show(MapOverlay.AddPlace)
    }

    // 以已有地点打开修改表单
    val startEdit: (Place) -> Unit = { place ->
        formViewModel.openEdit(place)
        overlay.show(MapOverlay.AddPlace)
    }

    val closeForm: () -> Unit = {
        overlay.hide()
        stopAdd()
    }

    val formEvents = PlaceFormEvents(
        onName = formViewModel::updateName,
        onDesc = formViewModel::updateDesc,
        onCost = formViewModel::updateCost,
        onTagInput = formViewModel::updateTagInput,
        onAddTag = formViewModel::addTag,
        onRemoveTag = formViewModel::removeTag,
        onRating = formViewModel::chooseRating,
        onUpload = formViewModel::upload,
        onRemoveImage = formViewModel::removeImage,
        onSubmit = formViewModel::submit,
        onClose = closeForm,
    )

    // 未登录时先弹登录窗
    val requireLogin: (() -> Unit) -> Unit = { action ->
        if (authState.session == null) overlay.show(MapOverlay.Login) else action()
    }

    // 底栏的添加钮在普通态与取点态之间切换
    val toggleAdd: () -> Unit = {
        if (addMode) {
            closeForm()
        } else {
            requireLogin {
                overlay.hide()
                amapPlace = null
                viewModel.clearSelection()
                addMode = true
            }
        }
    }

    // 表单提交成功后回到地图并刷新一次数据
    LaunchedEffect(formState.done) {
        if (!formState.done) return@LaunchedEffect
        Toast.makeText(context, R.string.place_form_saved, Toast.LENGTH_SHORT).show()
        closeForm()
        formViewModel.close()
        viewModel.reload(checkNotNull(formState.savedPlace))
    }

    val locationClient = remember(context) { LocationClient(context) }
    DisposableEffect(locationClient) {
        onDispose { locationClient.destroy() }
    }

    // 定位成功之后自动移动视角
    val showUserLocation: (LatLng) -> Unit = { position ->
        userLocation = position
        amap?.let { map ->
            val zoom = max(map.cameraPosition?.zoom ?: LocateZoom, LocateZoom)
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(position, zoom),
                LocateDurationMs,
                null,
            )
        }
    }

    // 定位按钮的定位会上报最新位置，冷启动那次不上报
    val locateUser: (notifyFailure: Boolean, report: Boolean) -> Unit = { notifyFailure, report ->
        locating = true
        locationClient.requestOnce { result ->
            locating = false
            when (result) {
                is LocationResult.Success -> {
                    showUserLocation(result.position)
                    if (report) {
                        authViewModel.reportLocation(
                            result.position.latitude,
                            result.position.longitude,
                            result.accuracy,
                        )
                    }
                }

                is LocationResult.Failure -> if (notifyFailure) {
                    Toast.makeText(
                        context,
                        when (result.reason) {
                            LocationFailure.PERMISSION -> R.string.location_error_permission
                            LocationFailure.SERVICES_UNAVAILABLE -> R.string.location_error_services
                            LocationFailure.UNKNOWN -> R.string.location_error_failed
                        },
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    // 冷启动自动定一次位
    LaunchedEffect(amap) {
        if (amap == null) return@LaunchedEffect
        if (LocationPermissions.none { it.isGranted(context) }) return@LaunchedEffect
        locateUser(false, false)
    }

    val requestLocationPermission = rememberPermissionLauncher(
        *LocationPermissions,
    ) { result ->
        when (result) {
            // 已授权
            PermissionResult.GRANTED -> locateUser(true, true)
            // 权限被拒
            PermissionResult.DENIED -> Unit
            // 引导去设置页
            PermissionResult.DENIED_PERMANENTLY -> showLocationPermissionGuide = true
        }
    }

    val windowSizeClass = currentWindowSizeClass()

    // 选中搜索结果后先放大到最大级别再显示地点卡片
    LaunchedEffect(searchBinding.state.focusedItem, amap) {
        val item = searchBinding.state.focusedItem ?: return@LaunchedEffect
        val map = amap ?: return@LaunchedEffect
        val target = LatLng(item.latitude, item.longitude)
        val placeId = item.placeId
        // 详情在相机动画期间并行加载
        placeId?.let(viewModel::openPlace)
        map.flyTo(target, map.maxZoomLevel, SearchDurationMs)
        if (placeId == null) {
            viewModel.clearSelection()
            // 高德结果等相机停稳后再标注并弹卡片
            searchPoi = SearchPoi(target, item.name)
            amapPlace = Place(
                name = item.name,
                address = item.address,
                latitude = item.latitude,
                longitude = item.longitude
            )
            overlay.show(MapOverlay.Place)
        } else {
            searchPoi = null
            amapPlace = null
            overlay.show(MapOverlay.Place)
        }
        searchViewModel.consumeFocus()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SaltTheme.colors.background)
    ) {
        // 顺路吃的路线只有面板在时才画在地图上
        val showAlongRoute =
            overlay.current == MapOverlay.AlongRoute || backToAlongRoute
        // 选定方案后地图只显示该方案检索到的地点
        val routeOnly = showAlongRoute &&
            alongRouteState.step == AlongRouteStep.Routes &&
            alongRouteState.chosenRoute != null
        val filtering = userPlacesState.ready
        val nodes = uiState.visibleNodes
        val markers = remember(
            nodes,
            filtering,
            routeOnly,
            alongRouteState.places,
            userPlacesState.places,
        ) {
            when {
                routeOnly -> alongRouteState.places.orEmpty().mapNotNull { place ->
                    val latitude = place.latitude ?: return@mapNotNull null
                    val longitude = place.longitude ?: return@mapNotNull null
                    MapClusterNode.Single(place, longitude, latitude).toMapMarker()
                }
                filtering -> userPlacesState.places.orEmpty().mapNotNull { place ->
                    val latitude = place.latitude ?: return@mapNotNull null
                    val longitude = place.longitude ?: return@mapNotNull null
                    MapClusterNode.Single(place, longitude, latitude).toMapMarker()
                }
                else -> nodes.mapNotNull { it.toMapMarker() }
            }
        }
        val selectedPlace = uiState.selectedPlace

        val density = LocalDensity.current.density
        val publishViewport: (AMap) -> Unit = { map ->
            val bounds = map.visibleBounds()
            val zoom = map.cameraPosition?.zoom
            // 筛选期间不按视野拉取附近地点
            val frozen = userPlacesViewModel.uiState.value.ready
            if (bounds != null && zoom != null && !frozen) {
                viewModel.updateViewport(
                    bounds = bounds,
                    zoom = zoom,
                    mapMaxZoom = ceil(map.maxZoomLevel).toInt().coerceAtMost(30),
                    clusterRadiusPx = ClusterRadius * density,
                )
            }
            map.cameraPosition?.target?.let(searchViewModel::updateCenter)
        }

        val alongRoutes = remember(alongRouteState.routes, alongRouteState.chosenRoute) {
            val chosen = alongRouteState.chosenRoute
            alongRouteState.routes.mapIndexed { position, plan ->
                MapRoute(
                    points = plan.points.map { LatLng(it.latitude, it.longitude) },
                    selected = if (chosen == null) position == 0 else chosen == position,
                )
            }
        }
        val alongEndpoints = remember(alongRouteState.origin, alongRouteState.destination) {
            listOfNotNull(
                alongRouteState.origin?.let { origin ->
                    MapEndpoint(LatLng(origin.point.latitude, origin.point.longitude), true)
                },
                alongRouteState.destination?.let { target ->
                    MapEndpoint(LatLng(target.point.latitude, target.point.longitude), false)
                },
            )
        }

        // 只有顺路吃面板在场时点地图才是取点
        val pickingAlongRoute =
            alongRouteState.picking != null && overlay.current == MapOverlay.AlongRoute

        AmapView(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(haze),
            // 手机端底栏常驻，地图 Logo 需要抬升
            logoBottomMargin = if (windowSizeClass == WindowSizeClass.Compact) PhoneOverlayHeight else 0.dp,
            markers = markers,
            clusterSnapshot = if (filtering || routeOnly) null else uiState.clusterSnapshot,
            userLocation = userLocation,
            searchPoi = searchPoi,
            routes = if (showAlongRoute) alongRoutes else emptyList(),
            routeEndpoints = if (showAlongRoute) alongEndpoints else emptyList(),
            selectedMarkerId = selectedPlace?.id,
            clusterMotion = settingsState.clusterMotion,
            onMarkerClick = clickMarker@ { marker ->
                // 顺路吃取点态下站点标记也算一个点
                if (pickingAlongRoute) {
                    pickAlongRoutePoint(marker.position, marker.name)
                    return@clickMarker
                }
                // 取点态下不响应站点标记
                if (addMode) return@clickMarker
                searchPoi = null
                amapPlace = null
                if (marker.clusterCount == null && marker.aggregateZoom == null) {
                    overlay.show(MapOverlay.Place)
                    // 筛选态与顺路吃结果的地点都不在聚合数据里
                    if (filtering || routeOnly) {
                        viewModel.openPlace(marker.id)
                    } else {
                        viewModel.selectPlace(marker.id)
                    }
                    // 把点中的地点移到地图中心
                    amap?.animateCamera(
                        CameraUpdateFactory.newLatLng(marker.position),
                        MarkerCenterDurationMs,
                        null,
                    )
                } else {
                    amap?.let { map ->
                        val zoom = map.cameraPosition.zoom
                        when (val action = viewModel.clusterClick(marker.id, zoom, map.maxZoomLevel)) {
                            is ClusterClick.Zoom -> {
                                overlay.hide()
                                map.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(marker.position, action.zoom),
                                    ClusterExpandDurationMs,
                                    null,
                                )
                            }
                            is ClusterClick.Members -> {
                                dismiss()
                                overlay.show(MapOverlay.ClusterMembers)
                            }
                            null -> Unit
                        }
                    }
                }
            },
            onMapClick = { position ->
                when {
                    pickingAlongRoute -> pickAlongRoutePoint(position, null)
                    addMode -> startCreate(position, "", "")
                    // 顺路吃面板不带遮罩 点地图不收起
                    overlay.current == MapOverlay.AlongRoute -> Unit
                    else -> {
                        dismiss()
                        searchPoi = null
                        amapPlace = null
                        overlay.hide()
                        viewModel.clearSelection()
                    }
                }
            },
            onPoiClick = { name, position ->
                when {
                    pickingAlongRoute -> pickAlongRoutePoint(position, name)
                    addMode -> startCreate(position, name, "")
                    else -> Unit
                }
            },
            onMapReady = { map ->
                amap = map

                // 地图加载完再取一次视野
                map.setOnMapLoadedListener { publishViewport(map) }

                // 相机停稳后重算视野
                map.setOnCameraChangeListener(object : AMap.OnCameraChangeListener {
                    override fun onCameraChange(position: CameraPosition?) = Unit

                    override fun onCameraChangeFinish(position: CameraPosition?) {
                        publishViewport(map)
                    }
                })
            }
        )

        amap?.let { JourneyMapLayer(it, journeyMap.points) }

        // 卡片上的操作，外部地点走新增，站内地点按权限走修改
        val cardPlace = amapPlace ?: selectedPlace
        val cardPlaceId = cardPlace?.id
        val navigateMissing = context.getString(R.string.place_navigate_missing)
        val notReady = context.getString(R.string.place_action_not_ready)
        val composeViewModel: JourneyComposeViewModel = viewModel()
        val shareTitle = context.getString(R.string.place_share_title)

        // 分享出去带地点名与站内链接
        val sharePlace: (Place) -> Unit = { target ->
            val link = target.id?.let { "https://www.dinnerparty.cc/p/$it" }.orEmpty()
            val body = listOf(target.name.orEmpty(), link)
                .filter { it.isNotBlank() }
                .joinToString("\n")
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, body)
                    },
                    shareTitle,
                )
            )
        }

        // 举报：预填地点名、编号与站内链接，类型直接落在「不良信息举报」
        val reportPlace: (Place) -> Unit = { target ->
            val placeId = target.id ?: 0L
            val name = target.name?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.feedback_unnamed_place)
            val prefill = context.getString(
                R.string.feedback_place_report_template,
                name,
                placeId,
                "https://www.dinnerparty.cc/p/$placeId",
            )
            feedbackViewModel.open(authState.session?.user?.id, prefill)
            overlay.push(MapOverlay.Feedback)
        }

        val publicPlace = cardPlaceId != null &&
            (cardPlace.moderationStatus == null || cardPlace.moderationStatus == "visible")
        val canCheckIn = publicPlace && (authState.session?.user?.banFlag ?: 0) == 0
        val commentWriteLabel = context.getString(
            if (cardPlace?.comments.orEmpty().any { it.mine }) {
                R.string.comment_edit_mine
            } else {
                R.string.comment_write
            }
        )
        // 写评论 / 修改我的评论 都要先登录
        val openComment: (Place) -> Unit = { target ->
            if (target.id == null) {
                toast(notReady)
            } else {
                requireLogin {
                    commentViewModel.open(target)
                    overlay.push(MapOverlay.Comment)
                }
            }
        }

        val cardOps = PlaceCardOps(
            flags = PlaceCardFlags(
                external = amapPlace != null,
                canEdit = selectedPlace?.canManage(authState.session?.user) == true,
                canManageComments = authState.session?.user?.hasPermission(AdminPermission.MANAGE_COMMENTS) == true,
                navigable = cardPlace?.latitude != null && cardPlace.longitude != null,
            ),
            favorite = FavoriteMark(
                favorited = cardPlaceId != null && cardPlaceId in favoriteIds,
                enabled = cardPlaceId != null,
            ),
            actions = PlaceCardActions(
                onNavigate = {
                    val target = cardPlace
                    if (target == null || !MapNavigation.start(context, target)) {
                        toast(navigateMissing)
                    }
                },
                onFavorite = {
                    requireLogin {
                        cardPlaceId?.let(favoritesViewModel::toggleFavorite)
                    }
                },
                onAdd = {
                    requireLogin {
                        amapPlace?.let { place ->
                            startCreate(
                                LatLng(place.latitude ?: 0.0, place.longitude ?: 0.0),
                                place.name.orEmpty(),
                                place.address.orEmpty(),
                            )
                        }
                    }
                },
                onEdit = { selectedPlace?.let(startEdit) },
            ),
            panels = PlacePanelActions(
                onComment = { cardPlace?.let(openComment) },
                onCheckIn = {
                    if (canCheckIn) requireLogin { overlay.push(MapOverlay.CheckIn) }
                    else toast(context.getString(R.string.check_in_unavailable))
                },
                onRating = { cardPlaceId?.let(ratingViewModel::open) },
            ),
            menu = PlaceMenuOps(
                open = overlay.current == MapOverlay.PlaceMenu,
                onOpen = { overlay.push(MapOverlay.PlaceMenu) },
                onDismiss = { overlay.popIfTop(MapOverlay.PlaceMenu) },
                onShare = { cardPlace?.let(sharePlace) },
                onDetails = { overlay.push(MapOverlay.PlaceDetails) },
                onRating = { cardPlaceId?.let(ratingViewModel::open) },
                // 修改记录（管理员可见）已停用，见 PlaceCardMenu.kt 的注释；接好接口再恢复
                // onHistory = { toast(notReady) },
                onReport = { cardPlace?.let { target -> requireLogin { reportPlace(target) } } },
            ),
            rating = PlaceRatingOps(
                open = cardPlaceId != null && ratingState.placeId == cardPlaceId,
                state = ratingState,
                onSelect = { score ->
                    if (authState.session == null) {
                        ratingViewModel.close()
                        overlay.show(MapOverlay.Login)
                    } else {
                        ratingViewModel.rate(score)
                    }
                },
                onWithdraw = { ratingViewModel.withdraw() },
                onRetry = ratingViewModel::retry,
                onClose = ratingViewModel::close,
            ),
            details = PlaceDetailsOps(
                diaries = uiState.diaries,
                onLoadDiaries = viewModel::loadDiaries,
                onLoadMoreDiaries = viewModel::loadMoreDiaries,
                onRetryDiaries = viewModel::retryDiaries,
                onOpenDiary = { diary ->
                    val stop = diary.stops.firstOrNull()?.stopId?.takeIf { it.isNotBlank() }
                    val query = stop?.let { "?stop=${Uri.encode(it)}" }.orEmpty()
                    nav.navigate("${AppRoutes.JourneyPublic}/${Uri.encode(diary.publicId)}$query") {
                        launchSingleTop = true
                    }
                },
                onRecordDiary = {
                    requireLogin {
                        composeViewModel.reset()
                        if (cardPlace?.latitude != null && cardPlace.longitude != null) {
                            composeViewModel.setCenter(
                                JourneyCenter(
                                    name = cardPlace.name.orEmpty(),
                                    lng = cardPlace.longitude,
                                    lat = cardPlace.latitude,
                                    source = JourneyCenterSources.Place,
                                )
                            )
                        }
                        nav.navigate(AppRoutes.JourneyCompose) { launchSingleTop = true }
                    }
                },
                comments = cardPlace?.comments.orEmpty(),
                commentWriteLabel = commentWriteLabel,
                onWriteComment = if (publicPlace) {
                    { cardPlace?.let(openComment) }
                } else {
                    null
                },
            ),
        )
        val formUi = PlaceFormUi(state = formState, events = formEvents)

        // 意见反馈与地点举报
        val feedbackUi = FeedbackUi(
            state = feedbackState,
            onOpen = {
                requireLogin {
                    feedbackViewModel.open(authState.session?.user?.id)
                    overlay.show(MapOverlay.Feedback)
                }
            },
            events = FeedbackEvents(
                onType = feedbackViewModel::setType,
                onContent = feedbackViewModel::setContent,
                onAddImage = feedbackViewModel::addImage,
                onRemoveImage = feedbackViewModel::removeImage,
                onSubmit = feedbackViewModel::submit,
                onClose = {
                    feedbackViewModel.close()
                    overlay.popIfTop(MapOverlay.Feedback)
                },
            ),
        )
        val feedbackSubmitted = context.getString(R.string.feedback_submitted)
        LaunchedEffect(feedbackState.submitted) {
            if (feedbackState.submitted) {
                toast(feedbackSubmitted)
                overlay.popIfTop(MapOverlay.Feedback)
                feedbackViewModel.consumeSubmitted()
            }
        }

        // 撰写评论 / 修改我的评论
        val commentUi = CommentUi(
            state = commentState,
            events = CommentEvents(
                onContent = commentViewModel::setContent,
                onScore = commentViewModel::setScore,
                onSubmit = commentViewModel::submit,
                onDelete = commentViewModel::delete,
                onClose = {
                    commentViewModel.close()
                    overlay.popIfTop(MapOverlay.Comment)
                },
            ),
        )

        // 住民地点筛选的操作
        val userPlacesOps = UserPlacesOps(
            onOpenPlace = openPlace,
            onProfile = {
                overlay.hide()
                profileViewModel.load(authState.session?.user?.id.orEmpty())
                nav.navigate(AppRoutes.Profile) { launchSingleTop = true }
            },
            onExit = {
                userPlacesViewModel.exit()
                overlay.hide()
                // 恢复后立即按当前视野重拉附近地点
                amap?.let(publishViewport)
            },
            onRetry = userPlacesViewModel::retry,
            onOpenList = { overlay.show(MapOverlay.UserPlaces) },
        )

        // 列表收起后筛选仍生效 用横条提示
        val chipVisible =
            userPlacesState.active && overlay.current != MapOverlay.UserPlaces

        // 收藏夹的操作 未登录时先弹登录窗
        val favoritesOps = FavoritesOps(
            onOpen = {
                val userId = authState.session?.user?.id
                if (userId == null) {
                    overlay.show(MapOverlay.Login)
                } else {
                    overlay.show(MapOverlay.Favorites)
                    favoritesViewModel.open(userId)
                }
            },
            onOpenPlace = openPlace,
            onRetry = favoritesViewModel::retry,
        )

        // 确认日记：站点核对、自动存草稿与公开预览
        val reviewViewModel: JourneyReviewViewModel = viewModel()
        val reviewState by reviewViewModel.uiState.collectAsStateWithLifecycle()
        val composeState by composeViewModel.uiState.collectAsStateWithLifecycle()
        val journeyComposeUi = JourneyComposeUi(
            state = composeState,
            events = JourneyComposeEvents(
                onBack = {
                    composeViewModel.reset()
                    nav.popBackStack()
                },
                onSaveDraft = { composeViewModel.save() },
                onSavedShown = composeViewModel::consumeSaved,
                onDraftSaved = {
                    composeViewModel.reset()
                    nav.popBackStack()
                },
                onText = composeViewModel::setText,
                onAddImage = composeViewModel::addImage,
                onMoveImage = composeViewModel::moveImage,
                onRetryImage = composeViewModel::retryImage,
                onRemoveImage = composeViewModel::removeImage,
                onCenter = composeViewModel::setCenter,
                onDates = { start, end, multiDay ->
                    composeViewModel.setMultiDay(multiDay)
                    composeViewModel.setStartDate(start)
                    composeViewModel.setEndDate(end)
                },
                onGenerate = composeViewModel::generate,
                onDismissTextOnly = composeViewModel::dismissTextOnly,
                onGenerated = { job ->
                    composeViewModel.reset()
                    nav.navigate("${AppRoutes.JourneyGeneration}/$job") {
                        popUpTo(AppRoutes.JourneyCompose) { inclusive = true }
                    }
                },
                onLatest = composeViewModel::restore,
                onDrafts = {
                    composeViewModel.reset()
                    nav.navigate(AppRoutes.JourneyDrafts) {
                        popUpTo(AppRoutes.JourneyCompose) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onManual = {
                    val compose = composeViewModel.uiState.value
                    composeViewModel.save { draftId, revision ->
                        reviewViewModel.reset()
                        reviewViewModel.start(
                            JourneyReviewSeed(
                                text = compose.text,
                                startDate = compose.startDate,
                                endDate = compose.endDate,
                                mediaIds = compose.photos.mapNotNull { it.mediaId },
                                center = compose.center?.let { center ->
                                    JsonObject().apply {
                                        addProperty("name", center.name)
                                        addProperty("city", center.city)
                                        addProperty("lng", center.lng)
                                        addProperty("lat", center.lat)
                                        addProperty("source", center.source)
                                    }
                                },
                                composeDraftId = draftId,
                                composeRevision = revision,
                                visibility = compose.visibility,
                                mediaNotes = compose.payload().mediaNotes.orEmpty(),
                            ),
                        )
                        composeViewModel.reset()
                        nav.navigate(AppRoutes.JourneyReview) {
                            popUpTo(AppRoutes.JourneyCompose) { inclusive = true }
                        }
                    }
                },
            ),
        )

        val journeyReviewUi = JourneyReviewUi(
            state = reviewState,
            events = JourneyReviewEvents(
                onBack = {
                    reviewViewModel.reset()
                    nav.popBackStack()
                },
                onTitle = reviewViewModel::setTitle,
                onSummary = reviewViewModel::setSummary,
                onPublicText = reviewViewModel::setPublicText,
                onVisibility = reviewViewModel::setVisibility,
                onStartDate = reviewViewModel::setStartDate,
                onEndDate = reviewViewModel::setEndDate,
                onRetrySync = reviewViewModel::retrySync,
                onForkDraft = reviewViewModel::forkDraft,
                onSave = reviewViewModel::save,
                onSaved = {
                    reviewViewModel.consumeDone()
                    if (overlay.contains(MapOverlay.Place)) viewModel.retryDiaries()
                    nav.popBackStack()
                },
                onDifferent = reviewViewModel::acknowledge,
                onInsertStop = reviewViewModel::addStop,
                onUnassignPhoto = reviewViewModel::unassignPhoto,
                onPhoto = reviewViewModel::addPhoto,
                onRemovePhoto = reviewViewModel::removeEntryPhoto,
                onTogglePhoto = reviewViewModel::togglePhotoPublic,
                onAssignPhoto = { mediaId, stopId ->
                    reviewViewModel.assignPhotoToStop(mediaId, stopId)?.let { toast(it) }
                },
                onAssignExcerpt = reviewViewModel::assignExcerpt,
                onRemoveStop = reviewViewModel::removeStop,
                onMoveStop = reviewViewModel::moveStop,
                onStopName = reviewViewModel::setStopName,
                onStopText = reviewViewModel::setStopText,
                onStopMood = reviewViewModel::setStopMood,
                onStopCategory = reviewViewModel::setStopCategory,
                onStopAt = reviewViewModel::setStopAt,
                onStopMapLink = reviewViewModel::setStopMapLink,
                onStopExpenseAdd = reviewViewModel::addExpense,
                onStopExpenseAmount = reviewViewModel::setExpenseAmount,
                onStopExpenseNote = reviewViewModel::setExpenseNote,
                onStopExpenseRemove = reviewViewModel::removeExpense,
                onStopPlace = reviewViewModel::setStopPlace,
            ),
        )

        // 日记入口 未登录时先弹登录窗
        val journeyEntryOps = JourneyEntryOps(
            mapMode = journeyMap,
            onOpen = {
                if (authState.session == null) {
                    overlay.show(MapOverlay.Login)
                } else {
                    overlay.show(MapOverlay.JourneyEntry)
                }
            },
            onComposer = {
                overlay.hide()
                nav.navigate(AppRoutes.JourneyCompose) { launchSingleTop = true }
            },
            onCalendar = {
                overlay.hide()
                nav.navigate(AppRoutes.JourneyCalendar) { launchSingleTop = true }
            },
        )

        val selectMember: (Place) -> Unit = { member ->
            if (overlay.current == MapOverlay.ClusterMembers) {
                viewModel.selectMember(member.id!!)?.let { place ->
                    dismiss()
                    searchPoi = null
                    amapPlace = null
                    overlay.show(MapOverlay.Place)
                    amap?.animateCamera(
                        CameraUpdateFactory.newLatLng(LatLng(place.latitude!!, place.longitude!!)),
                        MarkerCenterDurationMs,
                        null,
                    )
                }
            }
        }
        val closeCluster: () -> Unit = {
            if (overlay.current == MapOverlay.ClusterMembers) {
                viewModel.clearCluster()
                overlay.hide()
            }
        }
        LaunchedEffect(overlay.current) {
            if (overlay.current != MapOverlay.ClusterMembers) viewModel.clearCluster()
        }

        CompositionLocalProvider(
            LocalIsTablet provides (windowSizeClass != WindowSizeClass.Compact),
            LocalMapHaze provides haze,
            LocalLiquidGlass provides liquidGlass,
            LocalMotion provides settingsState.overlayMotion,
        ) {
            if (overlay.current == MapOverlay.CheckIn) {
                val session = authState.session
                if (cardPlaceId != null && canCheckIn && session != null) {
                    androidx.compose.runtime.key(cardPlaceId, session.token) {
                        CheckInDialog(
                            placeId = cardPlaceId,
                            name = cardPlace.name.orEmpty(),
                            close = { overlay.popIfTop(MapOverlay.CheckIn) },
                            onSuccess = {
                                viewModel.openPlace(cardPlaceId)
                                if (ratingState.placeId == cardPlaceId) ratingViewModel.open(cardPlaceId)
                            },
                        )
                    }
                } else {
                    LaunchedEffect(Unit) { overlay.popIfTop(MapOverlay.CheckIn) }
                }
            }
            when (windowSizeClass) {
                WindowSizeClass.Compact -> MainPhoneUI(
                    overlay = overlay,
                    authViewModel = authViewModel,
                    search = searchBinding,
                    locating = locating,
                    onLocateClick = { if (!locating) requestLocationPermission() },
                    place = amapPlace ?: selectedPlace,
                    cardOps = cardOps,
                    clusterPlaces = uiState.clusterPlaces,
                    onSelectCluster = selectMember,
                    onDismissCluster = closeCluster,
                    form = formUi,
                    feedback = feedbackUi,
                    comment = commentUi,
                    addMode = addMode,
                    onAddClick = toggleAdd,
                    onDismissPlaceCard = {
                        overlay.hide()
                        amapPlace = null
                        searchPoi = null
                        viewModel.clearSelection()
                    },
                    onSettingsClick = {
                        overlay.hide()
                        nav.navigate(AppRoutes.Settings) { launchSingleTop = true }
                    },
                    userPlaces = userPlacesState,
                    userPlacesOps = userPlacesOps,
                    chipVisible = chipVisible,
                    favorites = favoritesState,
                    favoritesOps = favoritesOps,
                    journey = journeyEntryOps,
                    alongRoute = alongRouteState,
                    alongRouteOps = alongRouteOps,
                    onAlongRouteClick = toggleAlongRoute,
                    account = AccountOps(
                        onLogout = authViewModel::logout,
                        onSettings = {
                            overlay.hide()
                            nav.navigate(AppRoutes.Settings) { launchSingleTop = true }
                        },
                        onProfile = {
                            overlay.hide()
                            profileViewModel.load(authState.session?.user?.id.orEmpty())
                            nav.navigate(AppRoutes.Profile) { launchSingleTop = true }
                        },
                        onMyPlaces = {
                            overlay.show(MapOverlay.UserPlaces)
                            userPlacesViewModel.open(authState.session?.user?.id.orEmpty())
                        },
                        onFavorites = favoritesOps.onOpen,
                    ),
                )

                WindowSizeClass.Medium, WindowSizeClass.Expanded -> MainPadUI(
                    overlay = overlay,
                    authViewModel = authViewModel,
                    search = searchBinding,
                    locating = locating,
                    onLocateClick = { if (!locating) requestLocationPermission() },
                    place = amapPlace ?: selectedPlace,
                    cardOps = cardOps,
                    clusterPlaces = uiState.clusterPlaces,
                    onSelectCluster = selectMember,
                    onDismissCluster = closeCluster,
                    form = formUi,
                    feedback = feedbackUi,
                    comment = commentUi,
                    addMode = addMode,
                    onAddClick = toggleAdd,
                    onDismissPlaceCard = {
                        overlay.hide()
                        amapPlace = null
                        searchPoi = null
                        viewModel.clearSelection()
                    },
                    onSettingsClick = {
                        overlay.hide()
                        nav.navigate(AppRoutes.Settings) { launchSingleTop = true }
                    },
                    userPlaces = userPlacesState,
                    userPlacesOps = userPlacesOps,
                    chipVisible = chipVisible,
                    favorites = favoritesState,
                    favoritesOps = favoritesOps,
                    journey = journeyEntryOps,
                    alongRoute = alongRouteState,
                    alongRouteOps = alongRouteOps,
                    onAlongRouteClick = toggleAlongRoute,
                    account = AccountOps(
                        onLogout = authViewModel::logout,
                        onSettings = {
                            overlay.hide()
                            nav.navigate(AppRoutes.Settings) { launchSingleTop = true }
                        },
                        onProfile = {
                            overlay.hide()
                            profileViewModel.load(authState.session?.user?.id.orEmpty())
                            nav.navigate(AppRoutes.Profile) { launchSingleTop = true }
                        },
                        onMyPlaces = {
                            overlay.show(MapOverlay.UserPlaces)
                            userPlacesViewModel.open(authState.session?.user?.id.orEmpty())
                        },
                        onFavorites = favoritesOps.onOpen,
                    ),
                )
            }

            AppNavHost(
                nav = nav,
                data = AppPageData(
                    settings = SettingsPageUi(
                        user = authState.session?.user,
                        avatarVersion = authState.session?.avatarVersion ?: 0L
                    ),
                    avatar = AvatarPageUi(
                        user = authState.session?.user,
                        avatarVersion = authState.session?.avatarVersion ?: 0L
                    ),
                    username = UsernamePageUi(
                        currentName = authState.session?.user?.username.orEmpty()
                    ),
                    theme = ThemePageUi(
                        darkTheme = settingsState.darkTheme,
                        followSystem = settingsState.followSystem,
                        liquidGlass = liquidGlass,
                    ),
                    mapSettings = MapSettingsPageUi(
                        centerLat = settingsState.centerLat,
                        centerLng = settingsState.centerLng,
                        zoom = settingsState.mapZoom,
                        clusterMotion = settingsState.clusterMotion,
                        overlayMotion = settingsState.overlayMotion,
                    ),
                    profile = ProfilePageUi(
                        profile = profileState.profile,
                        avatarVersion = authState.session?.avatarVersion ?: 0L,
                        busy = profileState.busy,
                        error = profileState.error,
                    ),
                    calendar = JourneyCalendarActions(
                        userId = authState.session?.user?.id,
                        onShare = { id -> nav.navigate("${AppRoutes.JourneyShare}/${Uri.encode(id)}") },
                        onDrafts = { nav.navigate(AppRoutes.JourneyDrafts) },
                        onJob = { job -> nav.navigate("${AppRoutes.JourneyGeneration}/$job") },
                        onGenerated = { id ->
                            reviewViewModel.restore(id)
                            nav.navigate(AppRoutes.JourneyReview) {
                                popUpTo("${AppRoutes.JourneyGeneration}/{jobId}") { inclusive = true }
                            }
                        },
                        onBlank = { date ->
                            reviewViewModel.startBlank(date)
                            nav.navigate(AppRoutes.JourneyReview)
                        },
                        onMaterial = { id ->
                            composeViewModel.restore(id)
                            nav.navigate(AppRoutes.JourneyCompose)
                        },
                        onReview = { id ->
                            reviewViewModel.restore(id)
                            nav.navigate(AppRoutes.JourneyReview)
                        },
                        mapMode = journeyMap,
                        onDetail = { id ->
                            nav.navigate("${AppRoutes.JourneyDetail}/${Uri.encode(id)}")
                        },
                        onEdit = { id, makePublic ->
                            reviewViewModel.editEntry(id, makePublic)
                            nav.navigate(AppRoutes.JourneyReview)
                        },
                        onWrite = { day ->
                            composeViewModel.reset()
                            composeViewModel.setStartDate(day)
                            nav.navigate(AppRoutes.JourneyCompose)
                        },
                    ),
                    journeyCompose = journeyComposeUi,
                    journeyReview = journeyReviewUi,
                ),
                ops = pageOps,
            )
        }
    }

    CompositionLocalProvider(
        LocalMapHaze provides haze,
        LocalLiquidGlass provides liquidGlass,
    ) {
        if (showLocationPermissionGuide) {
            YesNoContentDialog(
                title = stringResource(R.string.location_permission_title),
                onDismissRequest = { showLocationPermissionGuide = false },
                onConfirm = {
                    showLocationPermissionGuide = false
                    context.openAppSettings()
                },
                cancelText = stringResource(R.string.action_cancel),
                confirmText = stringResource(R.string.action_go_to_settings),
                content = { Text(text = stringResource(R.string.location_permission_guide)) },
            )
        }

        pendingAccountAction?.let { action ->
            val isLogout = action == AccountAction.LOGOUT_ALL
            YesNoContentDialog(
                useLiquidGlass = false,
                title = stringResource(
                    if (isLogout) R.string.account_logout_title else R.string.account_delete_title
                ),
                onDismissRequest = { pendingAccountAction = null },
                onConfirm = {
                    pendingAccountAction = null
                    when (action) {
                        AccountAction.LOGOUT_ALL -> authViewModel.logoutAll()
                        AccountAction.DELETE_ACCOUNT -> authViewModel.deleteAccount()
                    }
                },
                cancelText = stringResource(R.string.action_cancel),
                confirmText = stringResource(
                    if (isLogout) R.string.account_logout_confirm else R.string.account_delete_confirm
                ),
                content = {
                    Text(
                        text = stringResource(
                            if (isLogout) R.string.account_logout_content
                            else R.string.account_delete_content
                        )
                    )
                },
            )
        }
    }
}

/** 需要二次确认的账号操作。 */
internal enum class AccountAction {
    LOGOUT_ALL,
    DELETE_ACCOUNT
}

/** 定位权限。 */
private val LocationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

/** 聚合半径单位为 dp */
private const val ClusterRadius = 50.0

/** 点开聚合气泡时的相机动画时长。 */
private const val ClusterExpandDurationMs = 300L

/** 定位成功后至少放到这一级。 */
private const val LocateZoom = 18f

/** 相机飞到定位点的时长。 */
private const val LocateDurationMs = 400L

/** 点开地点时相机移到地图中心的时长。 */
private const val MarkerCenterDurationMs = 300L

/** 搜索结果定位的相机动画时长。 */
private const val SearchDurationMs = 300L

/** 筛选后只有一个地点时的缩放级别。 */
private const val UserPlacesZoom = 16f

/** 筛选后套住全部地点的边缘留白 单位像素。 */
private const val UserPlacesFitPad = 96

/** 筛选后套视野的相机动画时长。 */
private const val UserPlacesFitDurationMs = 400L

/** 顺路吃套视野时单条路线至少的点数。 */
private const val MinRouteFitPoints = 2

/** 顺路吃套视野的边缘留白 单位像素。 */
private const val AlongRouteFitPad = 120

/** 顺路吃套视野的相机动画时长。 */
private const val AlongRouteFitDurationMs = 400L

/** 地图取点的显示文案 保留五位小数。 */
private fun coordinateText(position: LatLng): String =
    String.format(Locale.US, "%.5f, %.5f", position.latitude, position.longitude)

/** 相机飞到目标点 动画结束后返回 */
private suspend fun AMap.flyTo(target: LatLng, zoom: Float, duration: Long) {
    suspendCancellableCoroutine { cont ->
        animateCamera(
            CameraUpdateFactory.newLatLngZoom(target, zoom),
            duration,
            object : AMap.CancelableCallback {
                override fun onFinish() {
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onCancel() {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        )
        cont.invokeOnCancellation { stopAnimation() }
    }
}

/** 地图当前可见的经纬度范围。 */
private fun AMap.visibleBounds(): MapBounds? {
    val bounds = projection?.visibleRegion?.latLngBounds ?: return null
    return MapBounds(
        minLng = bounds.southwest.longitude,
        minLat = bounds.southwest.latitude,
        maxLng = bounds.northeast.longitude,
        maxLat = bounds.northeast.latitude,
    )
}
