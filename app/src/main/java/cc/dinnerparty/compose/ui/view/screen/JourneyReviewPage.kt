package cc.dinnerparty.compose.ui.view.screen

import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.ui.view.content.JourneyMapPickDialog
import cc.dinnerparty.compose.data.journey.located
import cc.dinnerparty.compose.data.journey.numberOrNull
import cc.dinnerparty.compose.data.journey.JourneySpan
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.api.model.JourneyCommitReceipt
import cc.dinnerparty.compose.data.journey.JourneyShop
import cc.dinnerparty.compose.data.journey.JourneyDoc
import cc.dinnerparty.compose.data.journey.array
import cc.dinnerparty.compose.data.journey.flag
import cc.dinnerparty.compose.data.journey.objOrNull
import cc.dinnerparty.compose.data.journey.str
import cc.dinnerparty.compose.ui.viewmodel.JourneyPreviewState
import cc.dinnerparty.compose.ui.viewmodel.JourneyReviewState
import cc.dinnerparty.compose.ui.viewmodel.JourneySyncKind
import cc.dinnerparty.compose.ui.view.component.GlassDialog
import com.moriafly.salt.ui.dialog.DialogTitle
import com.moriafly.salt.ui.outerPadding
import cc.dinnerparty.compose.ui.view.content.JourneyDateDialog
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import cc.dinnerparty.compose.utils.decodeImage
import cc.dinnerparty.compose.utils.toJpegBytes
import com.google.gson.JsonObject
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 确认日记页的全部回调 */
data class JourneyReviewEvents(
    val onBack: () -> Unit = {},
    val onTitle: (String) -> Unit = {},
    val onSummary: (String) -> Unit = {},
    val onPublicText: (String) -> Unit = {},
    val onVisibility: (String) -> Unit = {},
    val onStartDate: (String) -> Unit = {},
    val onEndDate: (String) -> Unit = {},
    val onRetrySync: () -> Unit = {},
    val onForkDraft: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onSaved: () -> Unit = {},
    val onDifferent: (String, Long) -> Unit = { _, _ -> },
    val onInsertStop: (String?) -> String = { "" },
    val onUnassignPhoto: (String, String) -> Unit = { _, _ -> },
    val onPhoto: suspend (ByteArray, String?) -> Unit = { _, _ -> },
    val onRemovePhoto: (String) -> Unit = {},
    val onTogglePhoto: (String) -> Unit = {},
    val onAssignPhoto: (String, String) -> Unit = { _, _ -> },
    val onAssignExcerpt: (JourneySpan, String) -> Unit = { _, _ -> },
    val onRemoveStop: (String) -> Unit = {},
    val onMoveStop: (String, Int) -> Unit = { _, _ -> },
    val onStopName: (String, String) -> Unit = { _, _ -> },
    val onStopText: (String, String) -> Unit = { _, _ -> },
    val onStopMood: (String, String) -> Unit = { _, _ -> },
    val onStopCategory: (String, String) -> Unit = { _, _ -> },
    val onStopAt: (String, String, String) -> Unit = { _, _, _ -> },
    val onStopMapLink: (String, Boolean) -> Unit = { _, _ -> },
    val onStopExpenseAdd: (String) -> Unit = {},
    val onStopExpenseAmount: (String, Int, String) -> Unit = { _, _, _ -> },
    val onStopExpenseNote: (String, Int, String) -> Unit = { _, _, _ -> },
    val onStopExpenseRemove: (String, Int) -> Unit = { _, _ -> },
    val onStopPlace: (String, JourneyShop) -> Unit = { _, _ -> },
)

/** 确认日记页的入参 与其它全屏页一致 由 AppPageData 下发 */
data class JourneyReviewUi(
    val state: JourneyReviewState = JourneyReviewState(),
    val events: JourneyReviewEvents = JourneyReviewEvents(),
)

/** 确认日记：核对站点、编辑文档、按可见性保存 */
@Composable
fun JourneyReviewPage(
    state: JourneyReviewState,
    events: JourneyReviewEvents,
    modifier: Modifier = Modifier,
) {
    val doc = state.document ?: return
    val context = LocalContext.current
    var leaveOpen by remember { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    val askLeave: () -> Unit = leave@{
        if (state.saving || preparing || state.uploading > 0) return@leave
        if (state.sync == JourneySyncKind.Pending || (state.dirty && state.sync != JourneySyncKind.Saved)) {
            leaveOpen = true
        } else events.onBack()
    }
    BackHandler(onBack = askLeave)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(state.error) {
        if (state.error != null && listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var datesOpen by remember { mutableStateOf(false) }
    var shopStopId by remember { mutableStateOf<String?>(null) }
    var insertAfter by remember { mutableStateOf<String?>(null) }
    var mapOpen by remember { mutableStateOf(false) }
    var photoStop by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val pickNew: (String?) -> Unit = { after ->
        insertAfter = after
        shopStopId = null
        mapOpen = true
    }
    var assignPhotoId by remember { mutableStateOf<String?>(null) }
    var assignExcerpt by remember { mutableStateOf<JourneySpan?>(null) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(StopPhotoLimitInt),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val target = photoStop
        val stop = doc.array("stops").firstOrNull { it.asJsonObject.str("id") == target }?.asJsonObject
        val room = minOf(EntryPhotoLimitInt - photoCount(doc), StopPhotoLimitInt - (stop?.array("media_ids")?.size() ?: 0))
        preparing = true
        scope.launch {
            try {
                if (uris.size > room) {
                    val message = if (target == null) context.getString(R.string.journey_review_max_photos)
                        else context.getString(R.string.journey_review_max_stop_photos, StopPhotoLimitInt)
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
                for (uri in uris.take(room.coerceAtLeast(0))) {
                    val bytes = withContext(Dispatchers.IO) { decodeImage(context, uri).toJpegBytes() }
                    events.onPhoto(bytes, target)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Toast.makeText(context, error.localizedMessage ?: context.getString(R.string.journey_compose_image_failed), Toast.LENGTH_LONG).show()
            } finally {
                preparing = false
            }
        }
    }
    val pickPhoto = {
        if (!preparing && !state.saving) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    Box(modifier = modifier.fillMaxSize().background(SaltTheme.colors.background)) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            ReviewHeader(state = state, onBack = askLeave)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = ReviewPagePadding,
                    end = ReviewPagePadding,
                    top = 8.dp,
                    bottom = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.error?.let { item { NoticeBar(text = it, isError = true) } }
                state.message?.let { item { NoticeBar(text = it, isError = false) } }
                if (syncTrouble(state.sync)) {
                    item { SyncBar(state = state, events = events) }
                }
                if (state.previewState == JourneyPreviewState.Stale) {
                    item {
                        NoticeBar(
                            text = stringResource(R.string.journey_review_public_outdated),
                            isError = false,
                        )
                    }
                }
                item { PendingIssues(doc = doc) }
                item {
                    HeaderCard(
                        doc = doc,
                        events = events,
                        datesOpen = datesOpen,
                        onToggleDates = { datesOpen = !datesOpen },
                    )
                }
                items(doc.array("stops").size(), key = { doc.array("stops")[it].asJsonObject.str("id") }) { index ->
                    val stop = doc.array("stops")[index].asJsonObject
                    JourneyStopCard(
                        stop = stop,
                        index = index,
                        expanded = expandedId == stop.str("id"),
                        onExpand = { expandedId = if (expandedId == stop.str("id")) null else stop.str("id") },
                        total = doc.array("stops").size(),
                        isPublic = state.visibility == JourneyDoc.Public,
                        today = doc.str("start_date"),
                        endDate = doc.str("end_date"),
                        onPhotos = { photoStop = stop.str("id") },
                        onAddBelow = { pickNew(stop.str("id")) },
                        link = state.preview?.takeIf { state.previewState == JourneyPreviewState.Ready }?.links?.firstOrNull { it.str("stop_id") == stop.str("id") },
                        events = events,
                        onChooseShop = { shopStopId = stop.str("id") },
                    )
                }
                if (doc.array("stops").isEmpty) {
                    item { NoStopsCard(onAddStop = { pickNew(null) }) }
                }
                item {
                    EntryPhotosCard(
                        doc = doc,
                        isPublic = state.visibility == JourneyDoc.Public,
                        uploading = state.uploading,
                        events = events,
                        onPick = {
                            if (photoCount(doc) >= EntryPhotoLimitInt) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.journey_review_max_photos),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                pickPhoto()
                            }
                        },
                        onAssign = { assignPhotoId = it },
                    )
                }
                item {
                    UnassignedText(doc = doc) { assignExcerpt = it }
                }
                item { VisibilityCard(state = state, doc = doc, events = events) }
                item {
                    JourneyStopMap(doc.array("stops")) { index ->
                        expandedId = doc.array("stops")[index].asJsonObject.str("id")
                        val banners = listOf(state.error != null, state.message != null, syncTrouble(state.sync),
                            state.previewState == JourneyPreviewState.Stale).count { it }
                        scope.launch { listState.animateScrollToItem(banners + 2 + index) }
                    }
                }
                item { TotalsLine(doc = doc) }
            }
            androidx.compose.material3.HorizontalDivider(color = SaltTheme.colors.stroke, thickness = 0.5.dp)
            ReviewFooter(state = state, doc = doc, events = events, preparing = preparing)
        }
    }
    val stopId = shopStopId
    if (stopId != null && !mapOpen) {
        JourneyShopDialog(
            stop = doc.array("stops").first { it.asJsonObject.str("id") == stopId }.asJsonObject,
            onPick = { shop ->
                events.onStopPlace(stopId, shop)
                shopStopId = null
            },
            onMap = { mapOpen = true },
            onDismiss = { shopStopId = null },
        )
    }
    if (mapOpen) {
        val anchor = doc.array("stops").firstOrNull { it.asJsonObject.str("id") == (stopId ?: insertAfter) }?.asJsonObject
        val point = anchor?.takeIf { it.located() } ?: doc.objOrNull("source_input")?.objOrNull("center")
        val center = point?.takeIf { it.located() }?.let {
            JourneyCenter(lat = it.numberOrNull("lat")!!, lng = it.numberOrNull("lng")!!)
        }
        JourneyMapPickDialog(true, center, { picked ->
            val id = stopId ?: events.onInsertStop(insertAfter)
            val name = if (stopId == null) JourneyDoc.PendingShop else anchor?.str("name").orEmpty()
            events.onStopPlace(id, JourneyShop(name, picked.name, picked.lat, picked.lng))
            expandedId = id
            mapOpen = false
            shopStopId = null
        }, { mapOpen = false })
    }
    photoStop?.let { id ->
        val stop = doc.array("stops").firstOrNull { it.asJsonObject.str("id") == id }?.asJsonObject
        if (stop != null) StopPhotoDialog(doc, stop, events, onAdd = pickPhoto, close = { photoStop = null })
    }
    val photoId = assignPhotoId
    if (photoId != null) {
        StopPickerDialog(
            title = stringResource(R.string.journey_review_assign_photo),
            stops = doc.array("stops"),
            onPick = { target ->
                events.onAssignPhoto(photoId, target)
                assignPhotoId = null
            },
            onDismiss = { assignPhotoId = null },
        )
    }
    val sentence = assignExcerpt
    if (sentence != null) {
        StopPickerDialog(
            title = stringResource(R.string.journey_review_pick_stop),
            stops = doc.array("stops"),
            onPick = { target ->
                events.onAssignExcerpt(sentence, target)
                assignExcerpt = null
            },
            onDismiss = { assignExcerpt = null },
        )
    }
    if (datesOpen) {
        JourneyDateDialog(
            visible = true,
            startDate = doc.str("start_date"),
            endDate = doc.str("end_date"),
            multiDay = doc.str("end_date") != doc.str("start_date"),
            onChange = { start, end, _ ->
                events.onStartDate(start)
                events.onEndDate(end)
            },
            onDismissRequest = { datesOpen = false },
        )
    }
    if (leaveOpen) {
        YesNoContentDialog(
            title = stringResource(R.string.journey_review_leave_confirm),
            onDismissRequest = { leaveOpen = false },
            onConfirm = {
                leaveOpen = false
                events.onBack()
            },
            cancelText = stringResource(R.string.journey_review_leave_stay),
            confirmText = stringResource(R.string.journey_review_leave),
        )
    }
    state.done?.let { receipt ->
        LaunchedEffect(receipt) { events.onSaved() }
        ReceiptToast(receipt = receipt)
    }
}

/** 已保存结果的一次性提示 */
@Composable
private fun ReceiptToast(receipt: JourneyCommitReceipt) {
    val context = LocalContext.current
    val public = receipt.visibility == JourneyDoc.Public
    val text = if (public) {
        val base = stringResource(R.string.journey_review_saved_public, receipt.linked ?: 0)
        val created = receipt.createdPlaceIds?.size ?: 0
        if (created > 0) base + stringResource(R.string.journey_review_saved_public_created, created) else base
    } else {
        stringResource(R.string.journey_review_saved_private)
    }
    androidx.compose.runtime.LaunchedEffect(receipt) {
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** 标题栏与同步副标题 */
@Composable
private fun ReviewHeader(state: JourneyReviewState, onBack: () -> Unit) {
    val title = if (state.editingSaved) {
        stringResource(R.string.journey_review_edit_title)
    } else {
        stringResource(R.string.journey_review_title)
    }
    JourneyHeader(
        title, onBack.takeUnless { state.saving || state.uploading > 0 },
        subtitle = if (state.dirty) syncText(state.sync) else null,
    )
}

/** 同步状态文案 与 web 的 SYNC_TEXT 一致 */
@Composable
private fun syncText(kind: JourneySyncKind): String = when (kind) {
    JourneySyncKind.Saved -> stringResource(R.string.journey_review_sync_saved)
    JourneySyncKind.Waiting -> stringResource(R.string.journey_review_sync_waiting)
    JourneySyncKind.Saving -> stringResource(R.string.journey_review_sync_saving)
    JourneySyncKind.Offline -> stringResource(R.string.journey_review_sync_offline)
    JourneySyncKind.Conflict -> stringResource(R.string.journey_review_sync_conflict)
    JourneySyncKind.Pending -> stringResource(R.string.journey_review_sync_pending)
    JourneySyncKind.None -> ""
}

private fun syncTrouble(kind: JourneySyncKind): Boolean = kind == JourneySyncKind.Offline ||
    kind == JourneySyncKind.Conflict || kind == JourneySyncKind.Pending

/** 同步异常条 含重试与另存为新草稿 */
@Composable
private fun SyncBar(state: JourneyReviewState, events: JourneyReviewEvents) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SaltTheme.shapes.small)
            .background(SaltTheme.colors.subBackground)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = state.syncMessage ?: syncText(state.sync),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        if (state.sync == JourneySyncKind.Conflict) {
            JourneyTextAction(stringResource(R.string.journey_review_fork), onClick = events.onForkDraft)
        } else {
            JourneyTextAction(stringResource(R.string.journey_review_retry), onClick = events.onRetrySync)
        }
    }
}

/** 普通提示条 */
@Composable
private fun NoticeBar(text: String, isError: Boolean) {
    Text(
        text = text,
        color = if (isError) SaltTheme.colors.error else SaltTheme.colors.subText,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

/** 待确认站点 最多两条 + 省略一句 */
@Composable
private fun PendingIssues(doc: JsonObject) {
    val pending = doc.array("stops").mapNotNull { element ->
        val stop = if (element.isJsonObject) element.asJsonObject else return@mapNotNull null
        stop.takeIf { !it.flag("confirmed") }?.str("name")
    }
    if (pending.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.journey_review_issues),
            color = SaltTheme.colors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        pending.take(2).forEach { name ->
            Text(text = "· $name", color = SaltTheme.colors.subText, fontSize = 12.sp)
        }
        if (pending.size > 2) {
            Text(
                text = stringResource(R.string.journey_review_issues_hint, pending.size - 2),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
            )
        }
    }
}

/** 标题 摘要 日期 正文 */
@Composable
private fun HeaderCard(
    doc: JsonObject,
    events: JourneyReviewEvents,
    datesOpen: Boolean,
    onToggleDates: () -> Unit,
) {
    ReviewCard {
        ReviewFieldLine(label = stringResource(R.string.journey_review_field_title)) {
            ReviewTextField(
                value = doc.str("title"),
                placeholder = stringResource(R.string.journey_review_field_title),
                onValueChange = events.onTitle,
                singleLine = true,
            )
        }
        Text(
            text = summaryLine(doc),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
        )
        JourneyTextAction(
            stringResource(R.string.journey_review_edit_dates) + (if (datesOpen) " ▲" else " ▼"),
            onClick = onToggleDates,
        )

        ReviewFieldLine(label = stringResource(R.string.journey_review_field_body)) {
            ReviewTextField(
                value = doc.str("summary"),
                placeholder = stringResource(R.string.journey_review_body_placeholder),
                onValueChange = events.onSummary,
                singleLine = false,
            )
        }
        if (doc.str("public_text").isNotEmpty()) {
            ReviewFieldLine(label = stringResource(R.string.journey_review_field_public_text)) {
                ReviewTextField(
                    value = doc.str("public_text"),
                    placeholder = stringResource(R.string.journey_review_field_public_text),
                    onValueChange = events.onPublicText,
                    singleLine = false,
                )
            }
        }
    }
}

/** 摘要行 区间 · N 个地点 · N 个待确认 · 附近 */
@Composable
private fun summaryLine(doc: JsonObject): String {
    val stops = doc.array("stops")
    val pending = stops.count { element -> element.asJsonObject.flag("confirmed").not() }
    val range = journeyRangeLabel(doc.str("start_date"), doc.str("end_date"))
    val pendingText = if (pending > 0) {
        stringResource(R.string.journey_review_summary_pending, pending)
    } else {
        ""
    }
    val center = doc.objOrNull("source_input")?.objOrNull("center")?.str("name").orEmpty()
    val centerText = if (center.isNotEmpty()) {
        stringResource(R.string.journey_review_summary_center, center)
    } else {
        ""
    }
    return stringResource(R.string.journey_review_summary_line, range, stops.size(), pendingText, centerText)
}

/** 没有站点时的提示 */
@Composable
private fun NoStopsCard(onAddStop: () -> Unit) {
    ReviewCard {
        Text(text = stringResource(R.string.journey_review_no_stops), color = SaltTheme.colors.subText, fontSize = 12.sp)
        OutlineAction(stringResource(R.string.journey_review_add_on_map), onClick = onAddStop)
    }
}

/** 共 N 个地点 · 支出 ¥X */
@Composable
private fun TotalsLine(doc: JsonObject) {
    val stops = doc.array("stops")
    var total = 0.0
    stops.forEach { element ->
        element.asJsonObject.array("expenses").forEach { expense ->
            total += expense.asJsonObject.str("amount").toDoubleOrNull() ?: 0.0
        }
    }
    if (total <= 0.0) return
    Text(
        text = stringResource(R.string.journey_review_totals, stops.size(), money(total)),
        color = SaltTheme.colors.subText,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

private fun money(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else String.format("%.2f", value)

/** 底栏 主按钮与冲突提示 */
@Composable
private fun ReviewFooter(
    preparing: Boolean,
    state: JourneyReviewState,
    doc: JsonObject,
    events: JourneyReviewEvents,
) {
    val blocked = state.conflict > 0 && state.visibility == JourneyDoc.Public
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SaltTheme.colors.background)
            .padding(horizontal = ReviewPagePadding, vertical = 10.dp),
    ) {
        if (blocked) {
            Text(
                text = stringResource(R.string.journey_review_conflict_hint),
                color = SaltTheme.colors.subText,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                textAlign = TextAlign.Center,
            )
        }
        val label = when {
            state.saving -> stringResource(R.string.journey_review_saving)
            state.visibility != JourneyDoc.Public -> stringResource(R.string.journey_review_save_private)
            state.preview?.publication?.publicId != null ->
                stringResource(R.string.journey_review_save_update)
            else -> stringResource(R.string.journey_review_save_public)
        }
        val enabled = !preparing && !state.saving && state.uploading == 0 && !blocked && doc.array("stops").size() <= StopLimitInt
        JourneyButton(label, enabled, onClick = events.onSave)
    }
}

/** 卡片容器 */
@Composable
internal fun ReviewCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SaltTheme.colors.subBackground)
            .border(1.dp, SaltTheme.colors.stroke, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** 带标签的字段 */
@Composable
internal fun ReviewFieldLine(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, color = SaltTheme.colors.subText, fontSize = 14.sp)
        content()
    }
}

/** 单行或多行的文本框 */
@Composable
internal fun ReviewTextField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SaltTheme.colors.background)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 4,
            textStyle = TextStyle(color = SaltTheme.colors.text, fontSize = 14.sp),
            cursorBrush = SolidColor(SaltTheme.colors.highlight),
            modifier = Modifier.fillMaxWidth(),
        )
        if (value.isEmpty()) {
            Text(text = placeholder, color = SaltTheme.colors.subText, fontSize = 14.sp)
        }
    }
}

/** 当前整篇照片数量 */
internal fun photoCount(doc: JsonObject): Int = doc.array("entry_media_ids").size()

internal val ReviewPagePadding = 16.dp

internal const val EntryPhotoLimitInt = 60
internal const val StopPhotoLimitInt = 12
internal const val StopLimitInt = 60
