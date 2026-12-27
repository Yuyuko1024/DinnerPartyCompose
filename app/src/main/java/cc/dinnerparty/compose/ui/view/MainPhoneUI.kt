package cc.dinnerparty.compose.ui.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.ui.view.content.AboutContent
import cc.dinnerparty.compose.ui.view.content.AlongRouteContent
import cc.dinnerparty.compose.ui.view.content.AlongRouteOps
import cc.dinnerparty.compose.ui.view.content.ClusterMembersContent
import cc.dinnerparty.compose.ui.view.content.AccountContent
import cc.dinnerparty.compose.ui.view.content.AccountOps
import cc.dinnerparty.compose.ui.view.content.FavoritesContent
import cc.dinnerparty.compose.ui.view.content.FavoritesOps
import cc.dinnerparty.compose.ui.view.content.JourneyEntryContent
import cc.dinnerparty.compose.ui.view.content.JourneyEntryOps
import cc.dinnerparty.compose.ui.view.screen.JourneyReturn
import cc.dinnerparty.compose.ui.view.content.LoginContent
import cc.dinnerparty.compose.ui.view.content.phone.MapBottomBar
import cc.dinnerparty.compose.ui.view.component.MapFloatingActions
import cc.dinnerparty.compose.ui.view.content.MapMenuList
import cc.dinnerparty.compose.ui.view.component.MapSearchBar
import cc.dinnerparty.compose.ui.view.component.MapSearchBinding
import cc.dinnerparty.compose.ui.view.content.PanelMaxHeight
import cc.dinnerparty.compose.ui.view.content.phone.PhoneSheet
import cc.dinnerparty.compose.ui.view.content.phone.PlaceCardDialog
import cc.dinnerparty.compose.ui.view.content.PlaceCardOps
import cc.dinnerparty.compose.ui.view.content.PlaceDetailsContent
import cc.dinnerparty.compose.ui.view.content.PlaceFormContent
import cc.dinnerparty.compose.ui.view.content.PlaceFormUi
import cc.dinnerparty.compose.ui.view.content.PlaceRatingDialog
import cc.dinnerparty.compose.ui.view.content.SearchPanel
import cc.dinnerparty.compose.ui.view.content.FeedbackContent
import cc.dinnerparty.compose.ui.view.content.FeedbackUi
import cc.dinnerparty.compose.ui.view.content.CommentContent
import cc.dinnerparty.compose.ui.view.content.CommentUi
import cc.dinnerparty.compose.ui.view.content.UserPlacesContent
import cc.dinnerparty.compose.ui.view.content.UserPlacesChip
import cc.dinnerparty.compose.ui.view.content.UserPlacesOps
import cc.dinnerparty.compose.ui.viewmodel.AuthViewModel
import cc.dinnerparty.compose.ui.viewmodel.AlongRouteUiState
import cc.dinnerparty.compose.ui.viewmodel.FavoritesUiState
import cc.dinnerparty.compose.ui.viewmodel.UserPlacesUiState
import com.moriafly.salt.ui.UnstableSaltUiApi

/** 手机端浮层总高。 */
internal val PhoneOverlayHeight = 148.dp

/** 手机端地图浮层，底部依次是悬浮钮、搜索条、底栏，地点卡片从底部滑入。 */
@UnstableSaltUiApi
@Composable
fun MainPhoneUI(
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            MapFloatingActions(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 12.dp, bottom = 12.dp),
                locating = locating,
                onLocateClick = onLocateClick,
                addMode = addMode,
                onAddClick = onAddClick,
            )
            if (search.state.resultsVisible) {
                SearchPanel(
                    state = search.state,
                    actions = search.actions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = PanelMaxHeight)
                        .padding(horizontal = 12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (chipVisible) {
                UserPlacesChip(
                    state = userPlaces,
                    ops = userPlacesOps,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .padding(start = 12.dp, bottom = 8.dp)
                )
            }
            MapSearchBar(
                state = search.state,
                actions = search.actions,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            if (journey.mapMode.title != null) {
                JourneyReturn(journey.mapMode)
            } else MapBottomBar(
                modifier = Modifier.fillMaxWidth(),
                user = authState.session?.user,
                avatarVersion = authState.session?.avatarVersion ?: 0L,
                onMoreClick = { overlay.show(MapOverlay.Menu) },
                onJourneyClick = {
                    if (authState.session == null) {
                        overlay.show(MapOverlay.Login)
                    }
                    else {
                        overlay.show(MapOverlay.JourneyEntry)
                    }
                },
                onAddClick = onAddClick,
                adding = addMode,
                onAlongRouteClick = onAlongRouteClick,
                onAccountClick = {
                    if (authState.session == null) {
                        overlay.show(MapOverlay.Login)
                    }
                    else {
                        overlay.show(MapOverlay.Account)
                    }
                }
            )
        }

        PlaceCardDialog(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            // 详情或反馈二级浮层打开时卡片让位，关掉再回来
            place = place.takeIf {
                overlay.contains(MapOverlay.Place) &&
                    overlay.current != MapOverlay.PlaceDetails &&
                    overlay.current != MapOverlay.Feedback &&
                    overlay.current != MapOverlay.Comment
            },
            onDismissRequest = onDismissPlaceCard,
            ops = cardOps
        )

        // 卡片「详情与图片」的二级浮层，与一级卡片同一套 Sheet
        PhoneSheet(
            // 用 contains：在上面再压一层评论/举报时详情仍留在下面，关掉上层就回到底层
            visible = overlay.contains(MapOverlay.PlaceDetails),
            onDismissRequest = { overlay.popIfTop(MapOverlay.PlaceDetails) },
            modal = true
        ) {
            place?.let { target ->
                PlaceDetailsContent(
                    place = target,
                    ops = cardOps,
                    onClose = { overlay.popIfTop(MapOverlay.PlaceDetails) }
                )
            }
        }

        // 意见反馈与地点举报，和卡片同一套 Sheet
        PhoneSheet(
            visible = overlay.current == MapOverlay.Feedback,
            onDismissRequest = { overlay.popIfTop(MapOverlay.Feedback) },
            modal = true
        ) {
            FeedbackContent(
                state = feedback.state,
                events = feedback.events,
            )
        }

        // 写评论（评论 + 评价），和卡片同一套 Sheet
        PhoneSheet(
            visible = overlay.current == MapOverlay.Comment,
            onDismissRequest = { overlay.popIfTop(MapOverlay.Comment) },
            modal = true
        ) {
            CommentContent(
                state = comment.state,
                events = comment.events,
            )
        }

        // 详情里的评价行与「更多 → 评价」同一个弹窗，卡片让位后仍要能弹出来
        PlaceRatingDialog(
            visible = cardOps.rating.open && place != null,
            state = cardOps.rating.state,
            onSelect = cardOps.rating.onSelect,
            onWithdraw = cardOps.rating.onWithdraw,
            onRetry = cardOps.rating.onRetry,
            onDismissRequest = cardOps.rating.onClose,
        )

        PhoneSheet(
            value = clusterPlaces.takeIf { overlay.current == MapOverlay.ClusterMembers },
            onDismissRequest = onDismissCluster,
            modal = true,
        ) { places ->
            ClusterMembersContent(places, onSelectCluster, onDismissCluster)
        }

        // 添加或修改地点的表单
        PhoneSheet(
            visible = overlay.current == MapOverlay.AddPlace,
            onDismissRequest = form.events.onClose,
            modal = true
        ) {
            PlaceFormContent(state = form.state, events = form.events)
        }

        // 登录对话框
        PhoneSheet(
            visible = overlay.current == MapOverlay.Login,
            onDismissRequest = overlay::hide,
            modal = true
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

        // 账户对话框
        PhoneSheet(
            visible = overlay.current == MapOverlay.Account,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            AccountContent(
                modifier = Modifier.padding(16.dp),
                ops = account,
                user = authState.session?.user,
                avatarVersion = authState.session?.avatarVersion ?: 0L
            )
        }

        // 住民创建的地点
        PhoneSheet(
            visible = overlay.current == MapOverlay.UserPlaces,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            UserPlacesContent(
                state = userPlaces,
                ops = userPlacesOps,
                onClose = overlay::hide,
            )
        }

        // 收藏夹
        PhoneSheet(
            visible = overlay.current == MapOverlay.Favorites,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            FavoritesContent(
                state = favorites,
                ops = favoritesOps,
                onClose = overlay::hide,
            )
        }

        // 日记入口，写日记与日历两行
        PhoneSheet(
            visible = overlay.current == MapOverlay.JourneyEntry,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            JourneyEntryContent(
                ops = journey,
                onClose = overlay::hide,
            )
        }

        // 菜单对话框
        PhoneSheet(
            visible = overlay.current == MapOverlay.Menu,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            MapMenuList(
                modifier = Modifier.padding(vertical = 8.dp),
                onClose = overlay::hide,
                onFeedbackClick = feedback.onOpen,
                onAboutClick = { overlay.show(MapOverlay.About) }
            )
        }

        // 关于对话框
        PhoneSheet(
            visible = overlay.current == MapOverlay.About,
            onDismissRequest = overlay::hide,
            modal = true
        ) {
            AboutContent(onClose = overlay::hide)
        }

        // 顺路吃 不带遮罩 方便在地图上取点
        PhoneSheet(
            visible = overlay.current == MapOverlay.AlongRoute,
            onDismissRequest = onAlongRouteClick,
            modal = false
        ) {
            AlongRouteContent(
                state = alongRoute,
                ops = alongRouteOps,
                onClose = onAlongRouteClick,
            )
        }
    }
}

