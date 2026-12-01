package cc.dinnerparty.compose.ui.view.content.phone

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import cc.dinnerparty.compose.ui.view.component.LocalMotion
import cc.dinnerparty.compose.ui.view.component.OverlayEdgeGap
import cc.dinnerparty.compose.ui.view.component.blockTouch
import cc.dinnerparty.compose.ui.view.component.mapGlass
import cc.dinnerparty.compose.ui.view.component.rememberLastNonNull
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.launch
import java.util.concurrent.CancellationException

/**
 * 手机端底部浮层，从底部滑入滑出
 * 手柄区与内容区共用一套下拉位移，内容能滚动时优先让内容滚
 */
@Composable
fun <T : Any> PhoneSheet(
    value: T?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    modal: Boolean = false,
    expandable: Boolean = false,
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
    content: @Composable (T) -> Unit
) {
    // 滑入滑出动画期间保留内容
    val shown = rememberLastNonNull(value)
    // 关闭动效时只淡入淡出
    val motion = LocalMotion.current
    val sheetShape = SaltTheme.shapes.large

    // 返回手势的进度，1 为完全移出屏幕
    val backOffset = remember { Animatable(0f) }
    // 下拉位移直接写状态，跟着手指走，避免每个事件都开协程造成滞后
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val scrollState = rememberScrollState()
    var sheetHeight by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val expandDistancePx = with(density) { ExpandDistance.toPx() }
    val expandLimitPx = with(density) { ExpandDragLimit.toPx() }

    // 松手回弹
    val settleTo: (Float) -> Unit = { target ->
        scope.launch {
            animate(
                initialValue = dragOffset,
                targetValue = target,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)
            ) { current, _ ->
                dragOffset = current
            }
        }
    }

    // 松手后按位移与速度决定收起 回弹 还是关闭 手柄与内容区共用同一套阈值
    val settleDrag: (Float) -> Unit = { velocity ->
        when {
            expandable && !expanded &&
                (dragOffset <= -expandDistancePx || velocity <= -ExpandVelocity) -> {
                settleTo(0f)
                onExpandedChange(true)
            }
            expanded && (dragOffset >= expandDistancePx || velocity >= ExpandVelocity) -> {
                settleTo(0f)
                onExpandedChange(false)
            }
            dragOffset >= sheetHeight * DismissFraction ||
                velocity >= DismissVelocity -> onDismissRequest()
            else -> settleTo(0f)
        }
    }

    // 内容区手势 手柄能做的这里也要能做 内容能滚时先滚内容
    val sheetNestedScroll = remember(expandable, expanded) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (scrollState.value > 0) return Offset.Zero
                // 内容没得滚时才允许上拉 否则上拉是正常滚动
                if (available.y < 0f && scrollState.maxValue > 0) return Offset.Zero
                val lower = if (expandable && expanded) 0f else -expandLimitPx
                val next = (dragOffset + available.y).coerceIn(lower, sheetHeight)
                val consumed = next - dragOffset
                if (consumed == 0f) return Offset.Zero
                dragOffset = next
                return Offset(0f, consumed)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffset == 0f) return Velocity.Zero
                settleDrag(available.y)
                return available
            }
        }
    }

    PredictiveBackHandler(enabled = value != null) { progress ->
        try {
            progress.collect { backOffset.snapTo(it.progress) }
            onDismissRequest()
        }
        catch (_: CancellationException) {
            // 手势取消 回弹到原位
            scope.launch { backOffset.animateTo(0f) }
        }
    }

    // 重新弹出时复位
    LaunchedEffect(value) {
        if (value != null) {
            backOffset.snapTo(0f)
            dragOffset = 0f
            scrollState.scrollTo(0)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 模态遮罩 点击关闭
        AnimatedVisibility(
            visible = modal && value != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ScrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest
                    )
            )
        }

        AnimatedVisibility(
            visible = value != null,
            enter = if (motion) slideInVertically { it } else fadeIn(),
            exit = if (motion) slideOutVertically { it } else fadeOut(),
            modifier = modifier
                .onSizeChanged { sheetHeight = it.height.toFloat() }
                .graphicsLayer {
                    translationY = backOffset.value * size.height + dragOffset
                }
        ) {
            shown?.let {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OverlayEdgeGap)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = OverlayEdgeGap)
                        .nestedScroll(sheetNestedScroll)
                        .blockTouch()
                        .mapGlass(sheetShape)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxHeight * SheetMaxRatio)
                            .animateContentSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(HandleZone)
                                .pointerInput(value, expandable, expanded) {
                                    if (value == null) return@pointerInput
                                    val tracker = VelocityTracker()
                                    val handleLower = if (expandable && expanded) 0f else -expandLimitPx
                                    var dragged = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            tracker.resetTracking()
                                            dragged = dragOffset
                                        },
                                        onVerticalDrag = { change, amount ->
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            dragged = (dragged + amount).coerceIn(handleLower, sheetHeight)
                                            dragOffset = dragged
                                        },
                                        onDragEnd = {
                                            settleDrag(tracker.calculateVelocity().y)
                                        },
                                        onDragCancel = {
                                            settleTo(0f)
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = HandleWidth, height = HandleHeight)
                                    .clip(CircleShape)
                                    .background(SaltTheme.colors.subText.copy(alpha = HandleAlpha))
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                        ) {
                            content(it)
                        }
                    }
                }
            }
        }
    }
}

/** 手柄可拖动区域高度 */
private val HandleZone = 24.dp

private val HandleWidth = 36.dp

private val HandleHeight = 4.dp

private const val HandleAlpha = 0.35f

private const val DismissFraction = 0.25f

private const val DismissVelocity = 900f

/** 展开与收起的手势阈值 */
private val ExpandDistance = 36.dp

/** 未展开时允许向上拖动的橡皮筋距离 */
private val ExpandDragLimit = 48.dp

private const val ExpandVelocity = 350f

/** 面板最大高度占屏幕比例 */
private const val SheetMaxRatio = 0.92f

/** 手机端底部浮层 内容与数据无关 */
@Composable
fun PhoneSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    modal: Boolean = false,
    expandable: Boolean = false,
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    PhoneSheet(
        value = if (visible) Unit else null,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        modal = modal,
        expandable = expandable,
        expanded = expanded,
        onExpandedChange = onExpandedChange
    ) { content() }
}

/** 模态遮罩颜色 */
private val ScrimColor = Color.Black.copy(alpha = 0.32f)
