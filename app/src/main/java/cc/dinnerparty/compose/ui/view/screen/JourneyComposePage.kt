package cc.dinnerparty.compose.ui.view.screen

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyUnfinished
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.ui.view.component.GlassDialog
import cc.dinnerparty.compose.ui.view.content.JourneyDateDialog
import cc.dinnerparty.compose.ui.view.content.JourneyLocationDialog
import cc.dinnerparty.compose.ui.view.content.journeyCenterLabel
import cc.dinnerparty.compose.ui.view.content.journeyDayLabel
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import cc.dinnerparty.compose.ui.viewmodel.JourneyBlocker
import cc.dinnerparty.compose.ui.viewmodel.JourneyComposeState
import cc.dinnerparty.compose.ui.viewmodel.JourneyPhoto
import cc.dinnerparty.compose.ui.viewmodel.JourneyPhotoStatus
import cc.dinnerparty.compose.utils.decodeImage
import cc.dinnerparty.compose.utils.toJpegBytes
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi
import com.moriafly.salt.ui.dialog.DialogTitle
import com.moriafly.salt.ui.outerPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 写日记页的交互回调 */
class JourneyComposeEvents(
    val onBack: () -> Unit = {},
    val onSaveDraft: () -> Unit = {},
    val onSavedShown: () -> Unit = {},
    val onDraftSaved: () -> Unit = {},
    val onText: (String) -> Unit = {},
    val onAddImage: (Uri, ByteArray) -> Unit = { _, _ -> },
    val onMoveImage: (Int, Int) -> Unit = { _, _ -> },
    val onRetryImage: (Uri) -> Unit = {},
    val onRemoveImage: (Uri) -> Unit = {},
    val onCenter: (JourneyCenter?) -> Unit = {},
    val onDates: (String, String, Boolean) -> Unit = { _, _, _ -> },
    val onGenerate: (Boolean) -> Unit = {},
    val onDismissTextOnly: () -> Unit = {},
    val onGenerated: (String) -> Unit = {},
    val onLatest: suspend (String) -> Unit = {},
    val onDrafts: () -> Unit = {},
    val onManual: () -> Unit = {},
)

/** 写日记页状态与回调的组合 */
data class JourneyComposeUi(
    val state: JourneyComposeState = JourneyComposeState(),
    val events: JourneyComposeEvents = JourneyComposeEvents(),
)

/**
 * 写日记页 与 web JourneyComposer 一致 顶栏 图片 正文 大概在哪 记录日期 底部动作
 */
@OptIn(ExperimentalLayoutApi::class, UnstableSaltUiApi::class)
@Composable
fun JourneyComposePage(
    state: JourneyComposeState,
    events: JourneyComposeEvents,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locationOpen by remember { mutableStateOf(false) }
    var dateOpen by remember { mutableStateOf(false) }
    var leaveOpen by remember { mutableStateOf(false) }

    var preparing by remember { mutableStateOf(false) }
    var drafts by remember { mutableStateOf<JourneyUnfinished?>(null) }
    val busy = preparing || state.saving || state.jobId != null
    LaunchedEffect(state.loadedId) {
        if (state.loadedId == null) {
            try {
                drafts = JourneyRepo().unfinished()
            } catch (error: java.io.IOException) {
                Toast.makeText(context, R.string.journey_drafts_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    LaunchedEffect(state.jobId) {
        state.jobId?.let(events.onGenerated)
    }
    if (state.askTextOnly) {
        YesNoContentDialog(
            title = stringResource(R.string.journey_text_only),
            onDismissRequest = events.onDismissTextOnly,
            onConfirm = { events.onGenerate(true) },
            confirmText = stringResource(R.string.journey_date_done),
        ) {
            Text(stringResource(R.string.journey_text_only_hint), color = SaltTheme.colors.text)
        }
    }
    val remaining = PhotoLimit - state.photos.size
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PhotoLimit)
    ) { uris ->
        preparing = true
        scope.launch {
            try {
                for (uri in uris.take(remaining.coerceAtLeast(0))) {
                    try {
                        val bytes = withContext(Dispatchers.IO) { decodeImage(context, uri).toJpegBytes() }
                        events.onAddImage(uri, bytes)
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        Toast.makeText(context, R.string.journey_compose_image_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                preparing = false
            }
        }
    }

    val back: () -> Unit = {
        if (!busy) {
            if (state.hasContent) leaveOpen = true else events.onBack()
        }
    }
    BackHandler(onBack = back)

    LaunchedEffect(state.saved) {
        if (state.saved) {
            Toast.makeText(context, R.string.journey_compose_saved_toast, Toast.LENGTH_SHORT).show()
            events.onSavedShown()
            events.onDraftSaved()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SaltTheme.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        JourneyHeader(stringResource(R.string.journey_compose_title), back.takeUnless { busy }) {
            val canSave = !busy && (!state.hasContent || state.blocker == null)
            JourneyTextAction(stringResource(R.string.journey_compose_save_draft), canSave) {
                if (state.hasContent) events.onSaveDraft() else events.onBack()
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ComposePagePadding)
        ) {
            Spacer(Modifier.height(14.dp))
            val pending = drafts
            if (pending != null && pending.count > 0 && state.loadedId == null && !state.hasContent) {
                FlowRow(
                    Modifier.fillMaxWidth().clip(SaltTheme.shapes.medium)
                        .background(SaltTheme.colors.highlight.copy(alpha = 0.07f))
                        .border(1.dp, SaltTheme.colors.stroke, SaltTheme.shapes.medium).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.journey_draft_count, pending.count), fontSize = 14.sp)
                    }
                    pending.material.firstOrNull()?.let { latest ->
                        DraftAction(stringResource(R.string.journey_continue_latest), !busy) {
                            preparing = true
                            scope.launch {
                                try {
                                    events.onLatest(latest.id)
                                } catch (error: java.io.IOException) {
                                    Toast.makeText(context, R.string.journey_drafts_failed, Toast.LENGTH_LONG).show()
                                } finally {
                                    preparing = false
                                }
                            }
                        }
                    }
                    DraftAction(stringResource(R.string.journey_view_all), !busy, onClick = events.onDrafts)
                }
                Spacer(Modifier.height(14.dp))
            }
            PhotoSection(
                photos = state.photos,
                remaining = remaining,
                enabled = !busy,
                onAdd = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemove = events.onRemoveImage,
                onRetry = events.onRetryImage,
                onMove = events.onMoveImage,
            )
            Spacer(modifier = Modifier.height(SectionGap))

            Text(
                text = stringResource(R.string.journey_compose_text_label),
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            ComposeTextField(
                value = state.text,
                enabled = !busy,
                onChange = events.onText,
            )
            state.text.length.let { count ->
                if (count > TextLimit - CounterTail) {
                    Text(
                        text = stringResource(
                            R.string.journey_compose_text_counter,
                            count,
                            TextLimit,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.End,
                    )
                }
            }
            Spacer(modifier = Modifier.height(SectionGap))

            SettingRow(
                title = stringResource(R.string.journey_compose_center),
                value = journeyCenterLabel(state.center),
                hint = stringResource(R.string.journey_compose_center_hint),
                onClick = { if (!busy) locationOpen = true },
            )
            Spacer(modifier = Modifier.height(RowGap))
            SettingRow(
                title = stringResource(R.string.journey_compose_date),
                value = if (state.multiDay) {
                    journeyRangeLabel(state.startDate, state.endDate)
                } else {
                    journeyDayLabel(state.startDate)
                },
                onClick = { if (!busy) dateOpen = true },
            )

            Spacer(modifier = Modifier.height(ComposePagePadding))
        }
        ComposeFooter(
            state = if (preparing) state.copy(saving = true) else state,
            events = events,
        )
    }

    JourneyLocationDialog(
        visible = locationOpen,
        value = state.center,
        onChange = events.onCenter,
        onDismissRequest = { locationOpen = false },
    )

    JourneyDateDialog(
        visible = dateOpen,
        startDate = state.startDate,
        endDate = state.endDate,
        multiDay = state.multiDay,
        onChange = { start, end, multiDay ->
            events.onDates(start, end, multiDay)
            dateOpen = false
        },
        onDismissRequest = { dateOpen = false },
    )

    if (leaveOpen) {
        LeaveDialog(
            onCancel = { leaveOpen = false },
            onLeave = {
                leaveOpen = false
                events.onBack()
            },
        )
    }
}

/** 已选图片 计数与添加入口 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoSection(
    photos: List<JourneyPhoto>,
    remaining: Int,
    enabled: Boolean,
    onAdd: () -> Unit,
    onRemove: (Uri) -> Unit,
    onRetry: (Uri) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    Column {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            photos.forEachIndexed { index, photo ->
                Column {
                    PhotoTile(
                        photo = photo,
                        enabled = enabled,
                        onRemove = { onRemove(photo.uri) },
                        onRetry = { onRetry(photo.uri) },
                    )
                    if (photos.size > 1) Row {
                        OutlineAction("‹", enabled && index > 0) { onMove(index, -1) }
                        OutlineAction("›", enabled && index < photos.lastIndex) { onMove(index, 1) }
                    }
                }
            }
            if (remaining > 0) {
                AddTile(enabled = enabled, onAdd = onAdd)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.journey_compose_photo_count, photos.size, PhotoLimit),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
            )
            val unfinished = photos.count { it.status == JourneyPhotoStatus.Uploading }
            if (unfinished > 0) {
                Text(
                    text = " · " + stringResource(
                        R.string.journey_compose_photo_uploading_count,
                        unfinished,
                    ),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                )
            }
            val failed = photos.count { it.status == JourneyPhotoStatus.Failed }
            if (failed > 0) {
                Text(
                    text = " · " + stringResource(
                        R.string.journey_compose_photo_failed_count,
                        failed,
                    ),
                    color = SaltTheme.colors.error,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/** 一张已选图片 带状态角标与移除键 */
@OptIn(UnstableSaltUiApi::class)
@Composable
private fun PhotoTile(
    photo: JourneyPhoto,
    enabled: Boolean,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
) {
    val shape = SaltTheme.shapes.small
    var open by remember(photo.key) { mutableStateOf(false) }
    val model = if (photo.uri.scheme == "journey") journeyImage(photo.mediaId.orEmpty()) else photo.uri
    if (open) androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }) {
        AsyncImage(model, stringResource(R.string.journey_photo_preview), Modifier.fillMaxWidth().clickable { open = false })
    }
    Box(
        modifier = Modifier
            .size(TileSize)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().clickable { open = true },
            contentScale = ContentScale.Crop,
        )
        if (photo.status != JourneyPhotoStatus.Uploaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(enabled = enabled && photo.status == JourneyPhotoStatus.Failed) {
                        onRetry()
                    },
                contentAlignment = Alignment.Center,
            ) {
                val label = if (photo.status == JourneyPhotoStatus.Failed) {
                    stringResource(R.string.journey_compose_photo_failed)
                } else {
                    stringResource(R.string.journey_compose_photo_uploading)
                }
                Text(text = label, color = Color.White, fontSize = 11.sp)
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(48.dp)
                .clickable(enabled = enabled, onClick = onRemove)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.journey_compose_photo_remove),
                modifier = Modifier.size(18.dp),
                tint = Color.White,
            )
        }
    }
}

/** 添加入口 显示剩余张数 */
@OptIn(UnstableSaltUiApi::class)
@Composable
private fun AddTile(enabled: Boolean, onAdd: () -> Unit) {
    val stroke = SaltTheme.colors.stroke
    Column(
        modifier = Modifier
            .size(TileSize)
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(stroke, cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
            }
            .clickable(enabled = enabled, onClick = onAdd),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = stringResource(R.string.journey_compose_photo_add),
            modifier = Modifier.size(24.dp),
            tint = SaltTheme.colors.subText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.journey_compose_photo_add),
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
        )
    }
}

/** 正文输入框 */
@OptIn(UnstableSaltUiApi::class)
@Composable
private fun ComposeTextField(
    value: String,
    enabled: Boolean,
    onChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(SaltTheme.colors.subBackground, shape)
            .heightIn(min = FieldMinHeight)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .padding(12.dp)
    ) {
        val empty = value.isEmpty()
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(TextLimit)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FieldInnerMinHeight),
            enabled = enabled,
            textStyle = TextStyle(
                color = SaltTheme.colors.text,
                fontSize = 15.sp,
                lineHeight = 22.sp,
            ),
            cursorBrush = SolidColor(SaltTheme.colors.highlight),
            decorationBox = { inner ->
                Box {
                    if (empty) {
                        Text(
                            text = stringResource(R.string.journey_compose_text_hint),
                            color = SaltTheme.colors.subText,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

/** 设置行 标题 右侧当前值 可选提示 值超长时横向滚动不挤压标题 */
@OptIn(UnstableSaltUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SettingRow(
    title: String,
    value: String,
    hint: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SaltTheme.colors.subBackground)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = SaltTheme.colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Column(Modifier.weight(1f).padding(start = 12.dp), horizontalAlignment = Alignment.End) {
            Text(value, Modifier.basicMarquee(), color = SaltTheme.colors.text, fontSize = 15.sp, maxLines = 1)
            if (hint != null) {
                Spacer(Modifier.height(4.dp))
                Text(hint, color = SaltTheme.colors.subText, fontSize = 12.sp, textAlign = TextAlign.End)
            }
        }
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = SaltTheme.colors.subText,
        )
    }
}

@Composable
private fun DraftAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, Modifier.background(SaltTheme.colors.subBackground, CircleShape)
                .border(1.dp, SaltTheme.colors.stroke, CircleShape).padding(horizontal = 10.dp, vertical = 8.dp),
            color = SaltTheme.colors.text, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        )
    }
}

/** 底部操作与提交提示 */
@OptIn(UnstableSaltUiApi::class)
@Composable
private fun ComposeFooter(
    state: JourneyComposeState,
    events: JourneyComposeEvents,
) {
    androidx.compose.material3.HorizontalDivider(color = SaltTheme.colors.stroke, thickness = 0.5.dp)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ComposePagePadding).padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val blocker = state.blocker
        if (blocker != null || state.error != null) {
            Text(
                text = state.error ?: blockerText(requireNotNull(blocker), state.unfinished),
                color = if (state.error == null) SaltTheme.colors.subText else SaltTheme.colors.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        val ready = blocker == null && !state.saving && state.jobId == null
        JourneyButton(stringResource(if (state.saving) R.string.journey_compose_submitting else R.string.journey_compose_submit), ready) {
            events.onGenerate(false)
        }
        Box(
            Modifier.fillMaxWidth().clickable(enabled = ready, role = Role.Button, onClick = events.onManual)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Text(
                stringResource(R.string.journey_compose_manual), fontSize = 15.sp,
                textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium,
                color = SaltTheme.colors.highlight.copy(alpha = if (ready) 1f else 0.55f),
            )
        }
    }
}

/** 离开确认弹框 */
@OptIn(UnstableSaltUiApi::class)
@Composable
private fun LeaveDialog(
    onCancel: () -> Unit,
    onLeave: () -> Unit,
) {
    GlassDialog(onDismissRequest = onCancel) {
        DialogTitle(text = stringResource(R.string.journey_compose_leave_title))
        Column(modifier = Modifier.outerPadding()) {
            Text(
                text = stringResource(R.string.journey_compose_leave_message),
                color = SaltTheme.colors.subText,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        }
        Row(modifier = Modifier.outerPadding()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(SubmitHeight)
                    .clip(RoundedCornerShape(SubmitHeight / 2))
                    .background(SaltTheme.colors.subBackground)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = SaltTheme.colors.text,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(SubmitHeight)
                    .clip(RoundedCornerShape(SubmitHeight / 2))
                    .background(SaltTheme.colors.highlight)
                    .clickable(onClick = onLeave),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.journey_compose_leave_confirm),
                    color = SaltTheme.colors.onHighlight,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

/** 阻止提交的第一条原因 文案与 web 一致 */
@Composable
private fun blockerText(blocker: JourneyBlocker, unfinished: Int): String = when (blocker) {
    JourneyBlocker.Empty -> stringResource(R.string.journey_compose_blocker_empty)
    JourneyBlocker.Uploading -> stringResource(R.string.journey_compose_blocker_uploading, unfinished)
    JourneyBlocker.DateRange -> stringResource(R.string.journey_compose_blocker_date)
}

/** 页面左右内边距 */
private val ComposePagePadding = 16.dp

/** 分组间距 */
private val SectionGap = 18.dp

/** 两个设置行之间的间距 */
private val RowGap = 10.dp

/** 图片格子边长 */
private val TileSize = 108.dp
private val SubmitHeight = 50.dp

/** 正文框最小高度 */
private val FieldMinHeight = 116.dp

/** 正文输入区最小高度 */
private val FieldInnerMinHeight = 92.dp

/** 正文上限 与后端一致 */
private const val TextLimit = 12000

/** 图片张数上限 与后端一致 */
private const val PhotoLimit = 12

/** 接近上限时才显示字数 */
private const val CounterTail = 1000
