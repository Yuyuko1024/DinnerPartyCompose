package cc.dinnerparty.compose.ui.nav

/** 全屏页面的路由名 */
object AppRoutes {
    /** 地图主页 栈底且内容为空 触摸穿透到地图 */
    const val Map = "map"

    /** 住民主页 */
    const val Profile = "profile"

    /** 住民设置 */
    const val Settings = "settings"

    /** 个性化主题 */
    const val Theme = "theme"

    /** 主题皮肤 */
    const val Skin = "skin"

    /** 个性化地图 */
    const val MapSettings = "map_settings"

    /** 修改头像 */
    const val Avatar = "avatar"

    /** 修改住民名 */
    const val Username = "username"

    /** 修改通行密码 */
    const val Password = "password"

    const val JourneyDetail = "journey_detail"
    const val JourneyShare = "journey_share"
    const val JourneyPublic = "journey_public"
    const val JourneyCalendar = "journey_calendar"
    const val JourneyDrafts = "journey_drafts"
    const val JourneyGeneration = "journey_generation"
    const val JourneyCompose = "journey_compose"

    /** 确认日记 撰写页手动写或存草稿后进入 */
    const val JourneyReview = "journey_review"
}
