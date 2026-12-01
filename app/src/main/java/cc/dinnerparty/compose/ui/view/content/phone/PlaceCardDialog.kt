package cc.dinnerparty.compose.ui.view.content.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import cc.dinnerparty.compose.ui.view.content.PlaceRatingDialog
import cc.dinnerparty.compose.ui.view.content.placeCardMenuItems

/**
 * 地点卡片浮层，从底部滑入滑出
 * 二级菜单走独立窗口弹窗，由系统把卡片压暗
 */
@Composable
fun PlaceCardDialog(
    modifier: Modifier = Modifier,
    place: Place?,
    onDismissRequest: () -> Unit,
    ops: PlaceCardOps = PlaceCardOps(),
) {
    // 换一个地点就回到收起态
    var expanded by remember(place?.id) { mutableStateOf(false) }
    val menuItems = placeCardMenuItems(ops)

    Box(modifier = modifier.fillMaxSize()) {
        PhoneSheet(
            value = place,
            onDismissRequest = onDismissRequest,
            expandable = !ops.flags.external,
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) { shown ->
            PlaceCardContent(
                place = shown,
                onClose = onDismissRequest,
                expanded = expanded,
                onExpand = { expanded = !expanded },
                ops = ops
            )
        }
        OverlayDialog(
            visible = ops.menu.open && place != null,
            onDismissRequest = ops.menu.onDismiss,
        ) {
            PlaceCardMenuContent(
                title = place?.name.orEmpty(),
                items = menuItems,
                onDismiss = ops.menu.onDismiss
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
