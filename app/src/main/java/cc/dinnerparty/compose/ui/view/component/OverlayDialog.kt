package cc.dinnerparty.compose.ui.view.component

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import cc.dinnerparty.compose.ui.adaptive.LocalIsTablet
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.dialog.DialogDefaults
import kotlinx.coroutines.launch

/** 平板居中时的弹窗宽度 */
private val OverlayDialogWidth = 360.dp

/** 平板居中时的圆角 */
private val OverlayDialogCenterShape = RoundedCornerShape(20.dp)

/** 拖拽手柄区高度 与一级浮层一致 */
private val HandleZone = 24.dp

/** 手柄胶囊尺寸 */
private val HandleWidth = 36.dp
private val HandleHeight = 4.dp

/** 手柄透明度 */
private const val HandleAlpha = 0.35f

/** 下拉超过自身高度的这个比例就关闭 */
private const val DismissFraction = 0.25f

/** 下拉速度超过这个值就关闭 */
private const val DismissVelocity = 900f

/** 滑入滑出时长 */
private const val SlideMillis = 220

/**
 * 浮层上的二级弹窗
 * 手机端是可下拉关闭的底部弹窗 平板端居中
 * 独立窗口承载 由系统压暗下层 不叠液态玻璃
 */
@Composable
fun OverlayDialog(
    visible: Boolean,
    onDismissRequest: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!visible) return

    Dialog(
        onDismissRequest = { onDismissRequest?.invoke() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            /* 独立窗口不继承 Activity 的 adjustResize 输入框会被键盘挡住 这里补上 */
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        Box(modifier = Modifier.fillMaxSize().imePadding()) {
            if (LocalIsTablet.current) {
                CenterDialog(modifier = modifier, onDismissRequest = onDismissRequest, content = content)
            } else {
                BottomDialog(
                    modifier = modifier,
                    onDismissRequest = onDismissRequest,
                    content = content
                )
            }
        }
    }
}

/** 平板端 居中弹窗 */
@Composable
private fun CenterDialog(
    modifier: Modifier,
    onDismissRequest: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = OverlayDialogCenterShape
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onDismissRequest?.invoke() }
                )
        )
        Column(
            modifier = modifier
                .width(OverlayDialogWidth)
                .dropShadow(shape, DialogDefaults.ambientShadow)
                .dropShadow(shape, DialogDefaults.keyShadow)
                .background(SaltTheme.colors.background, shape)
                .padding(vertical = 8.dp),
            content = content
        )
    }
}

/** 手机端 贴底 下拉可关 圆角与边距跟一级浮层对齐 */
@Composable
private fun BottomDialog(
    modifier: Modifier,
    onDismissRequest: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val shape = SaltTheme.shapes.large
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }

    /* 松手结算 位移与速度共用阈值 只结算一次 */
    fun settle(velocity: Float) {
        val close = onDismissRequest != null &&
            (dragOffset > height * DismissFraction || velocity > DismissVelocity)
        scope.launch {
            if (close) {
                animate(
                    dragOffset,
                    height.toFloat(),
                    animationSpec = tween(durationMillis = SlideMillis)
                ) { value, _ ->
                    dragOffset = value
                }
                onDismissRequest?.invoke()
            }
            else {
                animate(
                    dragOffset,
                    0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)
                ) { value, _ ->
                    dragOffset = value
                }
            }
        }
    }

    /* 内容能滚时先滚内容 滚到顶后多余的下拉与手柄走同一套结算 */
    val sheetScroll = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (onDismissRequest == null || source != NestedScrollSource.UserInput) return Offset.Zero
            if (dragOffset <= 0f && available.y <= 0f) return Offset.Zero
            val next = (dragOffset + available.y).coerceIn(0f, height.toFloat())
            val used = next - dragOffset
            if (used == 0f) return Offset.Zero
            dragOffset = next
            return Offset(0f, used)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (dragOffset <= 0f) return Velocity.Zero
            settle(available.y)
            return available
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onDismissRequest?.invoke() }
                )
        )
        AnimatedVisibility(
            visibleState = shown,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = OverlayEdgeGap)
                    .graphicsLayer { translationY = dragOffset }
                    .navigationBarsPadding()
                    .padding(bottom = OverlayEdgeGap)
                    .dropShadow(shape, DialogDefaults.ambientShadow)
                    .dropShadow(shape, DialogDefaults.keyShadow)
                    .clip(shape)
                    .background(SaltTheme.colors.background)
                    .onSizeChanged { height = it.height }
                    .nestedScroll(sheetScroll)
                    .draggable(
                        enabled = onDismissRequest != null,
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            dragOffset = (dragOffset + delta).coerceAtLeast(0f)
                        },
                        onDragStopped = { velocity -> settle(velocity) }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HandleZone),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(HandleWidth, HandleHeight)
                            .clip(CircleShape)
                            .background(SaltTheme.colors.subText.copy(alpha = HandleAlpha))
                    )
                }
                content()
            }
        }
    }
}
