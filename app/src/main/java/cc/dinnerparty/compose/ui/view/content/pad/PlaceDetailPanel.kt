package cc.dinnerparty.compose.ui.view.content.pad

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.ui.view.content.PlaceCardContent
import cc.dinnerparty.compose.ui.view.content.PlaceCardMenuContent
import cc.dinnerparty.compose.ui.view.content.PlaceCardOps
import cc.dinnerparty.compose.ui.view.content.PlaceDetailsContent
import cc.dinnerparty.compose.ui.view.content.PlaceRatingDialog
import cc.dinnerparty.compose.ui.view.content.placeCardMenuItems

/**
 * 地点详情面板，从右侧滑入滑出
 * 二级菜单走独立窗口弹窗，由系统把面板压暗
 */
@Composable
fun PlaceDetailPanel(
    modifier: Modifier = Modifier,
    place: Place? = null,
    onDismissRequest: () -> Unit = {},
    ops: PlaceCardOps = PlaceCardOps(),
    detailsOpen: Boolean = false,
    onCloseDetails: () -> Unit = {},
) {
    // 换一个地点就回到收起态
    var expanded by remember(place?.id) { mutableStateOf(false) }
    val menuItems = placeCardMenuItems(ops)

    Box(modifier = modifier) {
        PadPanel(value = place) { shown ->
            // 「详情与图片」二级浮层在平板端换成侧板内容，关掉回到卡片
            if (detailsOpen) {
                PlaceDetailsContent(place = shown, ops = ops, onClose = onCloseDetails)
            } else {
                PlaceCardContent(
                    place = shown,
                    onClose = onDismissRequest,
                    expanded = expanded,
                    onExpand = { expanded = !expanded },
                    ops = ops
                )
            }
        }
        OverlayDialog(
            visible = ops.menu.open && place != null,
            onDismissRequest = ops.menu.onDismiss,
        ) {
            PlaceCardMenuContent(
                title = place?.name.orEmpty(),
                items = menuItems,
                onDismiss = ops.menu.onDismiss,
                showClose = true
            )
        }
        PlaceRatingDialog(
            visible = ops.rating.open && place != null,
            state = ops.rating.state,
            onSelect = ops.rating.onSelect,
            onWithdraw = ops.rating.onWithdraw,
            onRetry = ops.rating.onRetry,
            onDismissRequest = ops.rating.onClose,
        )
    }
}
