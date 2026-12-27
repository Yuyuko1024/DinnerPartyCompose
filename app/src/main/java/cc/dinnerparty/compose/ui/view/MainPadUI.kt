package cc.dinnerparty.compose.ui.view

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.api.model.User
import cc.dinnerparty.compose.ui.adaptive.WindowSizeClass
import cc.dinnerparty.compose.ui.adaptive.currentWindowSizeClass
import cc.dinnerparty.compose.ui.view.content.AboutContent
import cc.dinnerparty.compose.ui.view.content.AlongRouteContent
import cc.dinnerparty.compose.ui.view.content.AlongRouteOps
import cc.dinnerparty.compose.ui.view.content.ClusterMembersContent
import cc.dinnerparty.compose.ui.view.component.AccountChip
import cc.dinnerparty.compose.ui.view.content.AccountContent
import cc.dinnerparty.compose.ui.view.content.AccountOps
import cc.dinnerparty.compose.ui.view.component.CircleIconButton
import cc.dinnerparty.compose.ui.view.content.FavoritesContent
import cc.dinnerparty.compose.ui.view.content.FavoritesOps
import cc.dinnerparty.compose.ui.view.content.JourneyEntryContent
import cc.dinnerparty.compose.ui.view.content.JourneyEntryOps
import cc.dinnerparty.compose.ui.view.screen.JourneyReturn
import cc.dinnerparty.compose.ui.view.content.LoginContent
import cc.dinnerparty.compose.ui.view.component.MapFloatingActions
import cc.dinnerparty.compose.ui.view.content.pad.MapMenuPanel
import cc.dinnerparty.compose.ui.view.component.MapSearchBar
import cc.dinnerparty.compose.ui.view.component.MapSearchBinding
import cc.dinnerparty.compose.ui.view.content.pad.PadPanel
import cc.dinnerparty.compose.ui.view.content.PanelMaxHeight
import cc.dinnerparty.compose.ui.view.content.PlaceCardOps
import cc.dinnerparty.compose.ui.view.content.pad.PlaceDetailPanel
import cc.dinnerparty.compose.ui.view.content.PlaceFormContent
import cc.dinnerparty.compose.ui.view.content.PlaceFormUi
import cc.dinnerparty.compose.ui.view.content.FeedbackContent
import cc.dinnerparty.compose.ui.view.content.FeedbackUi
import cc.dinnerparty.compose.ui.view.content.CommentContent
import cc.dinnerparty.compose.ui.view.content.CommentUi
import cc.dinnerparty.compose.ui.view.content.SearchPanel
import cc.dinnerparty.compose.ui.view.content.UserPlacesChip
import cc.dinnerparty.compose.ui.view.content.UserPlacesContent
import cc.dinnerparty.compose.ui.view.content.UserPlacesOps
import cc.dinnerparty.compose.ui.viewmodel.AuthViewModel
import cc.dinnerparty.compose.ui.viewmodel.AlongRouteUiState
import cc.dinnerparty.compose.ui.viewmodel.FavoritesUiState
import cc.dinnerparty.compose.ui.viewmodel.UserPlacesUiState
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi

/** Header 内容高度，不含状态栏 */
private val HeaderContentHeight = 56.dp

/** 浮层与屏幕左右边缘的距离。 */
private val EdgePadding = 12.dp

/** 搜索框两侧为按钮预留的宽度。 */
private val SearchBarSideSpace = 100.dp

/** 搜索框最大宽度。 */
private val SearchBarMaxWidth = 400.dp

/** 悬浮钮与 Header 的间距。 */
private val FloatingActionTopPadding = 12.dp

/** 悬浮钮横移时长。 */
private const val FloatingActionDurationMs = 300

/** 筛选条与地图底边的距离。 */
private val ChipBottomPadding = 44.dp

/** 反馈表单比常规侧板宽一些，长文本更好读 */
private val FeedbackPanelWidth = 420.dp

/** Pad 端地图浮层，顶部 Header，下方右侧依次是详情面板、菜单面板与悬浮钮。 */
@UnstableSaltUiApi
@Composable
fun MainPadUI(
    modifier: Modifier = Modifier,
    overlay: MapOverlayManager = rememberMapOverlayManager(),
    authViewModel: AuthViewModel,
    search: MapSearchBinding,
    locating: Boolean = false,
    onLocateClick: () -> Unit = {},
    place: Place? = null,
    cardOps: PlaceCardOps = PlaceCardOps(),
    clusterPlaces: List<Place>? = null,
    onSelectCluster: (Place) -> Unit = {},
    onDismissCluster: () -> Unit = {},
    form: PlaceFormUi = PlaceFormUi(),
    feedback: FeedbackUi = FeedbackUi(),
    comment: CommentUi = CommentUi(),
    addMode: Boolean = false,
    onAddClick: () -> Unit = {},
    onDismissPlaceCard: () -> Unit = {},
    account: AccountOps = AccountOps(),
    onSettingsClick: () -> Unit = {},
    userPlaces: UserPlacesUiState = UserPlacesUiState(),
    userPlacesOps: UserPlacesOps = UserPlacesOps(),
    chipVisible: Boolean = false,
    favorites: FavoritesUiState = FavoritesUiState(),
    favoritesOps: FavoritesOps = FavoritesOps(),
    journey: JourneyEntryOps = JourneyEntryOps(),
    alongRoute: AlongRouteUiState = AlongRouteUiState(),
    alongRouteOps: AlongRouteOps = AlongRouteOps(),
    onAlongRouteClick: () -> Unit = {},
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    // 登录成功或退出登录后收起对应面板
    LaunchedEffect(authState.session, overlay.current) {
        when {
            overlay.current == MapOverlay.Login && authState.session != null -> overlay.hide()
            overlay.current == MapOverlay.Account && authState.session == null -> overlay.hide()
        }
    }

    BackHandler(enabled = overlay.current == MapOverlay.ClusterMembers, onBack = onDismissCluster)

    // 右侧被面板占住时悬浮钮横移到左侧
    val rightSideOccupied = overlay.current != null
    val horizontalBias by animateFloatAsState(
        targetValue = if (rightSideOccupied) -1f else 1f,
        animationSpec = tween(FloatingActionDurationMs),
        label = "floatingActionsBias"
    )

    Box(modifier = modifier.fillMaxSize()) {
        JourneyReturn(journey.mapMode, Modifier.align(Alignment.BottomCenter).widthIn(max = 460.dp))
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = HeaderContentHeight)
                .padding(horizontal = EdgePadding)
        ) {
            PlaceDetailPanel(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding),
                // 反馈或写评论面板打开时侧板让位，关掉再回来
                place = place.takeIf {
                    overlay.contains(MapOverlay.Place) &&
                        overlay.current != MapOverlay.Feedback &&
                        overlay.current != MapOverlay.Comment
                },
                onDismissRequest = onDismissPlaceCard,
                ops = cardOps,
                detailsOpen = overlay.current == MapOverlay.PlaceDetails,
                onCloseDetails = { overlay.popIfTop(MapOverlay.PlaceDetails) }
            )

            // 意见反馈与地点举报，桌面端用侧板（web 是 center 面板）
            PadPanel(
                visible = overlay.current == MapOverlay.Feedback,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding),
                width = FeedbackPanelWidth,
            ) {
                FeedbackContent(
                    state = feedback.state,
                    events = feedback.events,
                )
            }

            // 写评论（评论 + 评价），桌面端用侧板
            PadPanel(
                visible = overlay.current == MapOverlay.Comment,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding),
                width = FeedbackPanelWidth,
            ) {
                CommentContent(
                    state = comment.state,
                    events = comment.events,
                )
            }

            PadPanel(
                value = clusterPlaces.takeIf { overlay.current == MapOverlay.ClusterMembers },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = FloatingActionTopPadding),
            ) { places ->
                ClusterMembersContent(places, onSelectCluster, onDismissCluster)
            }

            MapMenuPanel(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding),
                expanded = overlay.current == MapOverlay.Menu,
                onFeedbackClick = feedback.onOpen,
                onAboutClick = { overlay.show(MapOverlay.About) },
                onDismissRequest = overlay::hide
            )

            PadPanel(
                visible = overlay.current == MapOverlay.About,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                AboutContent(onClose = overlay::hide)
            }

            PadPanel(
                visible = overlay.current == MapOverlay.Account,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                AccountContent(
                    modifier = Modifier.padding(16.dp),
                    ops = account,
                    user = authState.session?.user,
                    avatarVersion = authState.session?.avatarVersion ?: 0L
                )
            }
            PadPanel(
                visible = overlay.current == MapOverlay.Login,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                LoginContent(
                    state = authState,
                    onClose = overlay::hide,
                    onLogin = authViewModel::login,
                    onRegister = authViewModel::register,
                    onResetPassword = authViewModel::resetPassword,
                    onRequestRegisterCode = authViewModel::requestRegisterCode,
                    onRequestResetCode = authViewModel::requestResetCode,
                    onClearError = authViewModel::clearError
                )
            }
            // 添加或修改地点的表单
            PadPanel(
                visible = overlay.current == MapOverlay.AddPlace,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                PlaceFormContent(state = form.state, events = form.events)
            }
            MapFloatingActions(
                modifier = Modifier
                    .align(BiasAlignment(horizontalBias, -1f))
                    .padding(top = FloatingActionTopPadding),
                locating = locating,
                onLocateClick = onLocateClick,
                addMode = addMode,
                onAddClick = onAddClick,
                onFavoritesClick = favoritesOps.onOpen,
                onAlongRouteClick = onAlongRouteClick,
            )

            PadPanel(
                visible = overlay.current == MapOverlay.UserPlaces,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                UserPlacesContent(
                    state = userPlaces,
                    ops = userPlacesOps,
                    onClose = overlay::hide,
                )
            }

            PadPanel(
                visible = overlay.current == MapOverlay.Favorites,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                FavoritesContent(
                    state = favorites,
                    ops = favoritesOps,
                    onClose = overlay::hide,
                )
            }

            PadPanel(
                visible = overlay.current == MapOverlay.JourneyEntry,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                JourneyEntryContent(
                    ops = journey,
                    onClose = overlay::hide,
                )
            }

            PadPanel(
                visible = overlay.current == MapOverlay.AlongRoute,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = FloatingActionTopPadding)
            ) {
                AlongRouteContent(
                    state = alongRoute,
                    ops = alongRouteOps,
                    onClose = onAlongRouteClick,
                )
            }

            if (chipVisible) {
                UserPlacesChip(
                    state = userPlaces,
                    ops = userPlacesOps,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = ChipBottomPadding)
                )
            }

            if (search.state.resultsVisible) {
                SearchPanel(
                    state = search.state,
                    actions = search.actions,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = SearchBarMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = PanelMaxHeight)
                )
            }
        }

        PadHeader(
            modifier = Modifier.align(Alignment.TopCenter),
            search = search,
            user = authState.session?.user,
            avatarVersion = authState.session?.avatarVersion ?: 0L,
            onAccountClick = {
                if (authState.session == null) {
                    overlay.toggle(MapOverlay.Login)
                }
                else {
                    overlay.toggle(MapOverlay.Account)
                }
            },
            onMenuClick = { overlay.toggle(MapOverlay.Menu) }
        )
    }
}

/** 顶部 Header，左侧登录、中间搜索框、右侧菜单。 */
@UnstableSaltUiApi
@Composable
private fun PadHeader(
    modifier: Modifier = Modifier,
    search: MapSearchBinding,
    user: User? = null,
    avatarVersion: Long = 0L,
    onAccountClick: () -> Unit = {},
    onMenuClick: () -> Unit = {}
) {
    // 窄窗口下隐藏品牌名，给搜索框让位
    val showLabel = currentWindowSizeClass() != WindowSizeClass.Medium

    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(HeaderContentHeight),
            contentAlignment = Alignment.Center
        ) {
            MapSearchBar(
                state = search.state,
                actions = search.actions,
                modifier = Modifier
                    .padding(horizontal = SearchBarSideSpace)
                    .widthIn(max = SearchBarMaxWidth)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = EdgePadding)
            ) {
                if (user == null) {
                    Button(
                        onClick = onAccountClick,
                        text = stringResource(R.string.action_login),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                } else {
                    AccountChip(
                        onClick = onAccountClick,
                        user = user,
                        avatarVersion = avatarVersion,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                if (showLabel) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 20.sp,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(horizontal = 16.dp)
                    )
                }
            }
            CircleIconButton(
                imageVector = Icons.Outlined.Menu,
                contentDescription = stringResource(R.string.action_menu),
                onClick = onMenuClick,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = EdgePadding)
            )
        }
    }
}

