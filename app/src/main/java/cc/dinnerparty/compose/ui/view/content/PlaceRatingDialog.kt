package cc.dinnerparty.compose.ui.view.content

import androidx.compose.runtime.Composable
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.ui.viewmodel.PlaceRatingUiState

/**
 * 地点评价弹窗，叠在卡片之上的二级浮层
 * 手机端贴底可下拉关闭，平板端居中
 */
@Composable
fun PlaceRatingDialog(
    visible: Boolean,
    state: PlaceRatingUiState,
    onSelect: (Int) -> Unit,
    onWithdraw: () -> Unit,
    onRetry: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    OverlayDialog(visible = visible, onDismissRequest = onDismissRequest) {
        PlaceRatingPanelContent(
            state = state,
            onSelect = onSelect,
            onWithdraw = onWithdraw,
            onRetry = onRetry,
            onClose = onDismissRequest,
        )
    }
}
