package cc.dinnerparty.compose.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import cc.dinnerparty.compose.ui.view.screen.JourneyPublicPage
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import cc.dinnerparty.compose.ui.view.component.LocalMotion
import cc.dinnerparty.compose.ui.view.screen.AvatarPage
import cc.dinnerparty.compose.ui.view.screen.JourneyCalendarPage
import cc.dinnerparty.compose.ui.view.screen.JourneyDraftsPage
import cc.dinnerparty.compose.ui.view.screen.JourneyDetailPage
import cc.dinnerparty.compose.ui.view.screen.JourneySharePage
import cc.dinnerparty.compose.ui.view.screen.JourneyGenerationPage
import cc.dinnerparty.compose.ui.view.screen.JourneyComposePage
import cc.dinnerparty.compose.ui.view.screen.JourneyReviewPage
import cc.dinnerparty.compose.ui.view.screen.MapSettingsPage
import cc.dinnerparty.compose.ui.view.screen.PasswordPage
import cc.dinnerparty.compose.ui.view.screen.ProfilePage
import cc.dinnerparty.compose.ui.view.screen.SettingsPage
import cc.dinnerparty.compose.ui.view.screen.SkinPage
import cc.dinnerparty.compose.ui.view.screen.ThemePage
import cc.dinnerparty.compose.ui.view.screen.UsernamePage
import com.moriafly.salt.ui.UnstableSaltUiApi

/** 页面转场时长 */
private const val PageMs = 260

/** 全屏页面宿主 栈底是不绘制也不接收触摸的地图路由 */
@UnstableSaltUiApi
@Composable
fun AppNavHost(
    nav: NavHostController,
    data: AppPageData,
    ops: AppPageOps,
    modifier: Modifier = Modifier,
) {
    // 非预测性返回回调 让转场按固定时长跑满
    val pop: () -> Unit = { nav.popBackStack() }

    // 关闭动效时页面只淡入淡出
    val motion = LocalMotion.current

    NavHost(
        navController = nav,
        startDestination = AppRoutes.Map,
        modifier = modifier.fillMaxSize(),
        enterTransition = {
            if (motion) {
                slideInHorizontally(tween(PageMs)) { it } + fadeIn(tween(PageMs))
            } else {
                fadeIn(tween(PageMs))
            }
        },
        exitTransition = {
            if (motion) {
                slideOutHorizontally(tween(PageMs)) { -it } + fadeOut(tween(PageMs))
            } else {
                fadeOut(tween(PageMs))
            }
        },
        popEnterTransition = {
            if (motion) {
                slideInHorizontally(tween(PageMs)) { -it } + fadeIn(tween(PageMs))
            } else {
                fadeIn(tween(PageMs))
            }
        },
        popExitTransition = {
            if (motion) {
                slideOutHorizontally(tween(PageMs)) { it } + fadeOut(tween(PageMs))
            } else {
                fadeOut(tween(PageMs))
            }
        },
    ) {
        composable(
            route = AppRoutes.Map,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }

        composable(route = AppRoutes.Settings) {
            BackHandler { pop() }
            SettingsPage(ui = data.settings, ops = ops.settings)
        }

        composable(route = AppRoutes.Theme) {
            BackHandler { pop() }
            ThemePage(ui = data.theme, ops = ops.theme)
        }

        composable(route = AppRoutes.Skin) {
            BackHandler { pop() }
            SkinPage(ops = ops.skin)
        }

        composable(route = AppRoutes.MapSettings) {
            BackHandler { pop() }
            MapSettingsPage(ui = data.mapSettings, ops = ops.mapSettings)
        }

        composable(route = AppRoutes.Avatar) {
            BackHandler { pop() }
            AvatarPage(ui = data.avatar, ops = ops.avatar)
        }

        composable(route = AppRoutes.Username) {
            BackHandler { pop() }
            UsernamePage(ui = data.username, ops = ops.username)
        }

        composable(route = AppRoutes.Password) {
            BackHandler { pop() }
            PasswordPage(ops = ops.password)
        }

        composable(route = AppRoutes.Profile) {
            BackHandler { pop() }
            ProfilePage(ui = data.profile, ops = ops.profile)
        }

        composable(
            route = "${AppRoutes.JourneyPublic}/{publicId}?stop={stopId}",
            arguments = listOf(navArgument("stopId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }),
        ) { entry ->
            JourneyPublicPage(
                publicId = requireNotNull(entry.arguments?.getString("publicId")),
                stopId = entry.arguments?.getString("stopId"),
                onBack = pop,
                onPlace = ops.onShowPlace,
            )
        }

        composable(route = AppRoutes.JourneyCalendar) {
            JourneyCalendarPage(
                onBack = pop,
                actions = data.calendar,
            )
        }

        composable(route = "${AppRoutes.JourneyDetail}/{entryId}") { entry ->
            JourneyDetailPage(
                entryId = requireNotNull(entry.arguments?.getString("entryId")),
                onBack = pop,
                actions = data.calendar,
            )
        }

        composable(route = "${AppRoutes.JourneyShare}/{entryId}") { entry ->
            JourneySharePage(
                entryId = requireNotNull(entry.arguments?.getString("entryId")),
                userId = data.calendar.userId,
                onBack = pop,
            )
        }

        composable(route = AppRoutes.JourneyDrafts) {
            JourneyDraftsPage(onBack = pop, actions = data.calendar)
        }

        composable(route = "${AppRoutes.JourneyGeneration}/{jobId}") { entry ->
            JourneyGenerationPage(
                jobId = requireNotNull(entry.arguments?.getString("jobId")),
                onBack = {
                    nav.popBackStack()
                    nav.navigate(AppRoutes.JourneyDrafts) { launchSingleTop = true }
                },
                onReady = data.calendar.onGenerated,
            )
        }

        composable(route = AppRoutes.JourneyCompose) {
            // 页面内部自带返回确认 这里不再包 BackHandler
            JourneyComposePage(
                state = data.journeyCompose.state,
                events = data.journeyCompose.events,
            )
        }

        composable(route = AppRoutes.JourneyReview) {
            val ready = data.journeyReview.state.ready
            LifecycleResumeEffect(ready) {
                if (!ready) {
                    nav.navigate(AppRoutes.JourneyDrafts) {
                        popUpTo(AppRoutes.JourneyReview) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                onPauseOrDispose {}
            }
            JourneyReviewPage(
                state = data.journeyReview.state,
                events = data.journeyReview.events,
            )
        }
    }
}
