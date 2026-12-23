package cc.dinnerparty.compose.ui.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember

/** 地图浮层 */
enum class MapOverlay {
    /** 地点详情 */
    Place,

    /** 地点卡片的二级菜单 */
    PlaceMenu,

    /** 地点卡片的二级「详情与图片」 */
    PlaceDetails,

    /** 意见反馈（含地点举报） */
    Feedback,

    /** 写评论（评论 + 评价） */
    Comment,
    CheckIn,

    ClusterMembers,

    /** 登录 */
    Login,

    /** 管理账户 */
    Account,

    /** 住民创建的地点列表 收起后筛选仍保留 */
    UserPlaces,

    /** 收藏夹 */
    Favorites,

    /** 日记入口，写日记与日历同面板 */
    JourneyEntry,

    /** 更多菜单 */
    Menu,

    /** 关于 */
    About,

    /** 添加或修改地点 */
    AddPlace,

    /** 顺路吃 */
    AlongRoute,
}

/**
 * 浮层栈，后进先出。
 *
 * 栈底是主浮层，栈顶是盖在它上面的二级面板，两者同时存在，
 * 收起时只退一层，退到栈底再退一次才全关。
 */
@Stable
class MapOverlayManager {
    private val stack = mutableStateListOf<MapOverlay>()

    /** 栈顶浮层，null 表示没有浮层 */
    val current: MapOverlay?
        get() = stack.lastOrNull()

    /** 栈里是否有该浮层 */
    fun contains(overlay: MapOverlay): Boolean = overlay in stack

    /** 切到指定浮层，原有浮层全部收起 */
    fun show(overlay: MapOverlay) {
        stack.clear()
        stack.add(overlay)
    }

    /** 压在现有浮层之上 */
    fun push(overlay: MapOverlay) {
        stack.remove(overlay)
        stack.add(overlay)
    }

    /** 收起栈顶 */
    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    /** 只在该浮层位于栈顶时才收起 */
    fun popIfTop(overlay: MapOverlay) {
        if (current == overlay) pop()
    }

    /** 收起全部浮层 */
    fun hide() {
        stack.clear()
    }

    /** 已展开则收起，否则展开 */
    fun toggle(overlay: MapOverlay) {
        if (contains(overlay)) popIfTop(overlay) else show(overlay)
    }
}

/** 创建横跨手机与平板布局的浮层状态 */
@Composable
fun rememberMapOverlayManager(): MapOverlayManager = remember { MapOverlayManager() }
