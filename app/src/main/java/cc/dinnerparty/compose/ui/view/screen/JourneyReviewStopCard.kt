package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.data.journey.JourneySpan
import cc.dinnerparty.compose.data.journey.unassignedSpans
import cc.dinnerparty.compose.data.journey.originalText
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.journey.JourneyShop
import cc.dinnerparty.compose.data.journey.JourneyDoc
import cc.dinnerparty.compose.data.journey.shopCandidates
import cc.dinnerparty.compose.data.journey.array
import cc.dinnerparty.compose.data.journey.flag
import cc.dinnerparty.compose.data.journey.located
import cc.dinnerparty.compose.data.journey.numberOrNull
import cc.dinnerparty.compose.data.journey.objOrNull
import cc.dinnerparty.compose.data.journey.str
import cc.dinnerparty.compose.data.journey.stopText
import cc.dinnerparty.compose.data.repo.SearchRepo
import cc.dinnerparty.compose.ui.viewmodel.JourneyPreviewState
import cc.dinnerparty.compose.ui.viewmodel.JourneyReviewState
import cc.dinnerparty.compose.ui.viewmodel.JourneySyncKind
import cc.dinnerparty.compose.ui.view.component.GlassDialog
import com.moriafly.salt.ui.dialog.DialogTitle
import com.moriafly.salt.ui.outerPadding
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.moriafly.salt.ui.ItemDropdown
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.UnstableSaltUiApi
import com.moriafly.salt.ui.popup.PopupMenuItem
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

/** 单个地点卡片 头部 文字 位置 工具与补充信息 */
@Composable
internal fun JourneyStopCard(
    stop: JsonObject,
    index: Int,
    expanded: Boolean,
    onExpand: () -> Unit,
    total: Int,
    isPublic: Boolean,
    today: String,
    endDate: String,
    onPhotos: () -> Unit,
    onAddBelow: () -> Unit,
    link: JsonObject?,
    events: JourneyReviewEvents,
    onChooseShop: () -> Unit,
) {
    val id = stop.str("id")
    val name = stop.str("name")
    var removeAsk by remember(id) { mutableStateOf(false) }
    ReviewCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(SaltTheme.colors.highlight),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "${index + 1}", color = SaltTheme.colors.onHighlight, fontSize = 12.sp)
            }
            Text(
                text = name.ifBlank { stringResource(R.string.journey_stop_pending_shop) },
                color = SaltTheme.colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            Badge(text = badgeText(stop))
        }
        FlowRow { stop.array("media_ids").forEach { JourneyThumb(it.asString) } }
        Text(
            text = textLabel(stop, isPublic),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
        )
        ReviewTextField(
            value = stop.stopText(),
            placeholder = stringResource(R.string.journey_stop_text_placeholder),
            onValueChange = { events.onStopText(id, it) },
            singleLine = false,
        )
        if (stop.str("excerpt_edited").isNotEmpty() && stop.originalText().isNotEmpty()) {
            JourneyTextAction(stringResource(R.string.journey_stop_restore)) {
                events.onStopText(id, stop.originalText())
            }
        }
        Text(
            text = locationLine(stop),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlineAction(text = stringResource(R.string.journey_stop_choose), onClick = onChooseShop)
            OutlineAction(
                text = stringResource(R.string.journey_stop_photos, stop.array("media_ids").size()),
                onClick = onPhotos,
            )
        }
        if (isPublic && link?.str("action") == "conflict") {
            link.array("duplicates").forEach { element ->
                val match = element.asJsonObject
                val placeId = match.get("id").asLong
                Text(match.str("name") + " · " + match.str("address"), color = SaltTheme.colors.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlineAction(stringResource(R.string.journey_same_shop)) {
                        events.onStopPlace(id, JourneyShop(match.str("name"), match.str("address"),
                            match.get("lat").asDouble, match.get("lng").asDouble, placeId))
                    }
                    OutlineAction(stringResource(R.string.journey_other_shop)) { events.onDifferent(id, placeId) }
                }
            }
        }
        if (isPublic) {
            MapLine(stop = stop, link = link) { value -> events.onStopMapLink(id, value) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlineAction(
                text = stringResource(R.string.journey_stop_move_up),
                enabled = index > 0,
                onClick = { events.onMoveStop(id, -1) },
            )
            OutlineAction(
                text = stringResource(R.string.journey_stop_move_down),
                enabled = index < total - 1,
                onClick = { events.onMoveStop(id, 1) },
            )
            OutlineAction(
                text = stringResource(R.string.journey_stop_add_below),
                enabled = total < StopLimitInt,
                onClick = onAddBelow,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            JourneyTextAction(stringResource(R.string.journey_stop_more) + if (expanded) " ▲" else " ▼", onClick = onExpand)
            JourneyTextAction(stringResource(R.string.journey_stop_remove), color = SaltTheme.colors.error) { removeAsk = true }
        }
        if (expanded) {
            MoreFields(
                stop = stop,
                today = today,
                endDate = endDate,
                events = events,
            )
        }
    }
    if (removeAsk) {
        ConfirmDialog(
            title = stringResource(R.string.journey_stop_remove),
            message = stringResource(R.string.journey_stop_confirm_remove, name),
            confirm = stringResource(R.string.journey_stop_remove),
            onConfirm = {
                removeAsk = false
                events.onRemoveStop(id)
            },
            onDismiss = { removeAsk = false },
        )
    }
}

/** 补充信息 店名 到访时间 心情 分类 支出 */
@Composable
private fun MoreFields(
    stop: JsonObject,
    today: String,
    endDate: String,
    events: JourneyReviewEvents,
) {
    val id = stop.str("id")
    ReviewFieldLine(label = stringResource(R.string.journey_stop_field_name)) {
        ReviewTextField(
            value = stop.str("name"),
            placeholder = stringResource(R.string.journey_stop_field_name),
            onValueChange = { events.onStopName(id, it) },
            singleLine = true,
        )
    }
    VisitTimeField(
        value = stop.str("at"),
        startDate = today,
        endDate = endDate,
        onValueChange = { day, time -> events.onStopAt(id, day, time) },
    )
    MoodField(current = stop.str("mood")) { events.onStopMood(id, it) }
    if (stop.numberOrNull("place_id") == null) {
        ReviewFieldLine(label = stringResource(R.string.journey_stop_field_category)) {
            ReviewTextField(
                value = stop.str("category"),
                placeholder = stringResource(R.string.journey_stop_field_category),
                onValueChange = { events.onStopCategory(id, it) },
                singleLine = true,
            )
        }
    }
    Expenses(
        stop = stop,
        events = events,
    )
}

/** 到访时间 多日行程可填日期 单日只填时间 */
@Composable
private fun VisitTimeField(
    value: String,
    startDate: String,
    endDate: String,
    onValueChange: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val multiDay = endDate != startDate
    val day = value.take(10)
    val time = value.drop(11).take(5)
    ReviewFieldLine(label = stringResource(R.string.journey_stop_field_time)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (multiDay) {
                OutlineAction(day.ifEmpty { startDate }) {
                    val start = java.time.LocalDate.parse(startDate)
                    val end = java.time.LocalDate.parse(endDate)
                    val initial = runCatching { java.time.LocalDate.parse(day) }.getOrDefault(start).coerceIn(start, end)
                    val zone = java.time.ZoneId.systemDefault()
                    android.app.DatePickerDialog(context, { _, year, month, date ->
                        onValueChange(java.time.LocalDate.of(year, month + 1, date).toString(), time)
                    }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                        datePicker.minDate = start.atStartOfDay(zone).toInstant().toEpochMilli()
                        datePicker.maxDate = end.atStartOfDay(zone).toInstant().toEpochMilli()
                    }.show()
                }
            }
            OutlineAction(time.ifEmpty { "–:–" }, !multiDay || day.isNotEmpty()) {
                val initial = runCatching { java.time.LocalTime.parse(time) }.getOrDefault(java.time.LocalTime.NOON)
                android.app.TimePickerDialog(context, { _, hour, minute ->
                    onValueChange(if (multiDay) day else startDate, java.time.LocalTime.of(hour, minute).toString())
                }, initial.hour, initial.minute, true).show()
            }
            if (value.isNotEmpty()) OutlineAction("×") { onValueChange("", "") }
        }
    }
}

@OptIn(UnstableSaltUiApi::class)
@Composable
private fun MoodField(current: String, onPick: (String) -> Unit) {
    val none = stringResource(R.string.journey_stop_mood_none)
    ItemDropdown(
        text = stringResource(R.string.journey_stop_field_mood),
        value = current.ifEmpty { none },
        modifier = Modifier.fillMaxWidth().clip(SaltTheme.shapes.small).background(SaltTheme.colors.background),
    ) {
        MoodChoices.forEach { mood ->
            PopupMenuItem(
                text = mood.ifEmpty { none },
                selected = current == mood,
                onClick = {
                    state.dismiss()
                    onPick(mood)
                },
            )
        }
    }
}

/** 实际支出 每笔金额与说明 */
@Composable
private fun Expenses(stop: JsonObject, events: JourneyReviewEvents) {
    val id = stop.str("id")
    val expenses = stop.array("expenses")
    ReviewFieldLine(label = stringResource(R.string.journey_stop_field_expenses)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            expenses.forEachIndexed { index, element ->
                val expense = if (element.isJsonObject) element.asJsonObject else return@forEachIndexed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ReviewTextField(
                        value = expense.str("amount"),
                        placeholder = "0",
                        onValueChange = { events.onStopExpenseAmount(id, index, it) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    ReviewTextField(
                        value = expense.str("note"),
                        placeholder = stringResource(R.string.journey_stop_expense_note),
                        onValueChange = { events.onStopExpenseNote(id, index, it) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).padding(start = 6.dp),
                    )
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.journey_delete),
                        tint = SaltTheme.colors.subText,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { events.onStopExpenseRemove(id, index) }
                            .padding(13.dp),
                    )
                }
            }
            OutlineAction(
                text = stringResource(R.string.journey_stop_add_expense),
                enabled = expenses.size() < 30,
                onClick = { events.onStopExpenseAdd(id) },
            )
        }
    }
}

/** 地图关联行 勾选框与说明 */
@Composable
private fun MapLine(stop: JsonObject, link: JsonObject?, onChange: (Boolean) -> Unit) {
    val linked = stop.flag("map_link", true)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.journey_stop_map_line, when (link?.str("action")) {
                "link" -> stringResource(R.string.journey_stop_map_action_link)
                "create" -> stringResource(R.string.journey_stop_map_action_create)
                else -> link?.str("message")?.takeIf { it.isNotBlank() } ?: mapAction(stop, linked)
            }),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
        )
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChange(!linked) },
            verticalAlignment = Alignment.CenterVertically) {
            CheckSquare(
                checked = linked,
            )
            Text(
                text = stringResource(R.string.journey_stop_map_link),
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

/** 地图动作说明 本地推断 与后端 message 近似 */
@Composable
private fun mapAction(stop: JsonObject, linked: Boolean): String {
    val name = stop.str("name")
    return when {
        !linked -> stringResource(R.string.journey_stop_map_unlinked)
        name.isBlank() || name == JourneyDoc.PendingShop ->
            stringResource(R.string.journey_stop_map_unnamed)
        stop.numberOrNull("place_id") != null -> stringResource(R.string.journey_stop_map_action_link)
        stop.located() -> stringResource(R.string.journey_stop_map_action_create)
        else -> stringResource(R.string.journey_stop_map_unlocated_msg)
    }
}

/** 勾选方块 */
@Composable
internal fun CheckSquare(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) SaltTheme.colors.highlight else SaltTheme.colors.background)
            .border(1.dp, SaltTheme.colors.stroke, RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Text(text = "✓", color = SaltTheme.colors.onHighlight, fontSize = 12.sp)
        }
    }
}

/** 胶囊形次要按钮 */
@Composable
internal fun OutlineAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.CircleShape
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) SaltTheme.colors.text else SaltTheme.colors.subText.copy(alpha = 0.66f),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
}

/** 小徽标 */
@Composable
private fun Badge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(SaltTheme.colors.background)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text = text, color = SaltTheme.colors.subText, fontSize = 10.sp)
    }
}

@Composable
private fun badgeText(stop: JsonObject): String = when {
    stop.flag("confirmed") -> stringResource(R.string.journey_stop_badge_confirmed)
    !stop.located() -> stringResource(R.string.journey_stop_badge_unlocated)
    else -> stringResource(R.string.journey_stop_badge_pending)
}

@Composable
private fun textLabel(stop: JsonObject, isPublic: Boolean): String {
    val edited = stop.str("excerpt_edited").isNotEmpty()
    val fromSource = stop.originalText().isNotEmpty()
    val label = when {
        edited -> stringResource(R.string.journey_stop_text_edited)
        fromSource -> stringResource(R.string.journey_stop_text_source)
        else -> stringResource(R.string.journey_stop_text_label)
    }
    return if (isPublic) label + stringResource(R.string.journey_stop_public_note) else label
}

@Composable
private fun locationLine(stop: JsonObject): String {
    val address = stop.str("address")
    if (!stop.located()) return stringResource(R.string.journey_stop_unlocated)
    val base = address.ifEmpty { stringResource(R.string.journey_stop_address) }
    return if (stop.numberOrNull("place_id") != null) {
        "$base · ${stringResource(R.string.journey_review_shop_local)}"
    } else {
        base
    }
}

/** 整篇照片 添加 移除 归站 公开切换 */
@Composable
internal fun EntryPhotosCard(
    doc: JsonObject,
    isPublic: Boolean,
    uploading: Int,
    events: JourneyReviewEvents,
    onPick: () -> Unit,
    onAssign: (String) -> Unit,
) {
    val ids = doc.array("entry_media_ids")
    ReviewCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.journey_review_photos, ids.size() + uploading),
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            OutlineAction(
                text = stringResource(R.string.journey_review_add_photo),
                enabled = ids.size() + uploading < EntryPhotoLimitInt,
                onClick = onPick,
            )
        }
        if (uploading > 0) {
            Text(
                text = stringResource(R.string.journey_compose_photo_uploading_count, uploading),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
            )
        }
        if (ids.isEmpty() && uploading == 0) {
            Text(text = stringResource(R.string.journey_review_no_photos), color = SaltTheme.colors.subText, fontSize = 12.sp)
            return@ReviewCard
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ids.forEach { element ->
                val mediaId = runCatching { element.asString }.getOrNull() ?: return@forEach
                PhotoTile(
                    mediaId = mediaId,
                    isPublic = isPublic && doc.array("stops").none { stop ->
                        stop.asJsonObject.array("media_ids").any { it.asString == mediaId }
                    },
                    published = isPublished(doc, mediaId),
                    events = events,
                    onAssign = onAssign,
                )
            }
        }
        Text(
            text = stringResource(R.string.journey_review_photo_hint),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
        )
    }
}

/** 一张照片 未放到地点时 公开模式下可切换公开 */
@Composable
private fun PhotoTile(
    mediaId: String,
    isPublic: Boolean,
    published: Boolean,
    events: JourneyReviewEvents,
    onAssign: (String) -> Unit,
) {
    Column(
        modifier = Modifier.width(94.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(SaltTheme.shapes.small)
                .background(SaltTheme.colors.background)
                .border(1.dp, SaltTheme.colors.stroke, SaltTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            JourneyThumb(mediaId)
        }
        JourneyTextAction(stringResource(R.string.journey_review_photo_assign_short)) { onAssign(mediaId) }
        if (isPublic) {
            val label = if (published) R.string.journey_review_photo_public else R.string.journey_review_photo_private
            JourneyTextAction(stringResource(label), color = SaltTheme.colors.subText) { events.onTogglePhoto(mediaId) }
        }
        JourneyTextAction(stringResource(R.string.journey_review_photo_remove_short), color = SaltTheme.colors.error) {
            events.onRemovePhoto(mediaId)
        }
    }
}

/** 照片是否在公开白名单里 */
private fun isPublished(doc: JsonObject, mediaId: String): Boolean =
    doc.array("public_media_ids").any { runCatching { it.asString }.getOrNull() == mediaId }

/** 还没归属到地点的原话 */
@Composable
internal fun UnassignedText(doc: JsonObject, onAssign: (JourneySpan) -> Unit) {
    val sentences = remember(doc) { unassignedSpans(doc) }
    if (sentences.isEmpty()) return
    ReviewCard {
        Text(
            text = stringResource(R.string.journey_review_unassigned, sentences.size),
            color = SaltTheme.colors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = stringResource(R.string.journey_review_unassigned_hint),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
        )
        sentences.forEach { sentence ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = sentence.text,
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                JourneyTextAction(stringResource(R.string.journey_review_assign_to)) { onAssign(sentence) }
            }
        }
    }
}

/** 可见性 公开统计 查看将公开的内容 */
@Composable
internal fun VisibilityCard(
    state: JourneyReviewState,
    doc: JsonObject,
    events: JourneyReviewEvents,
) {
    var open by remember { mutableStateOf(false) }
    val counts = state.counts
    val public = state.visibility == JourneyDoc.Public
    ReviewCard {
        Text(
            text = stringResource(R.string.journey_review_visibility),
            color = SaltTheme.colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SaltTheme.colors.background)
                .padding(3.dp),
        ) {
            SegmentButton(
                text = stringResource(R.string.journey_review_public),
                selected = public,
                modifier = Modifier.weight(1f),
            ) { events.onVisibility(JourneyDoc.Public) }
            SegmentButton(
                text = stringResource(R.string.journey_review_private),
                selected = !public,
                modifier = Modifier.weight(1f),
            ) { events.onVisibility(JourneyDoc.Private) }
        }
        if (public) {
            val created = counts?.create ?: 0
            val linked = counts?.link ?: 0
            val conflict = counts?.conflict ?: 0
            val countsText = stringResource(R.string.journey_review_public_counts, created, linked) +
                if (conflict > 0) {
                    stringResource(R.string.journey_review_public_conflicts, conflict)
                } else {
                    ""
                }
            Text(text = countsText, color = SaltTheme.colors.subText, fontSize = 12.sp)
            when (state.previewState) {
                JourneyPreviewState.Loading ->
                    Text(
                        text = stringResource(R.string.journey_review_preview_updating),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                    )
                JourneyPreviewState.None, JourneyPreviewState.Error ->
                    Text(
                        text = stringResource(R.string.journey_review_preview_on_save),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                    )
                else -> Text(
                    text = stringResource(
                        R.string.journey_review_public_scope,
                        counts?.publicStops ?: 0,
                        counts?.publicPhotos ?: 0,
                    ),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                )
            }
            if (counts?.emptyPublic == true) {
                Text(
                    text = stringResource(R.string.journey_review_empty_public),
                    color = SaltTheme.colors.error,
                    fontSize = 11.sp,
                )
            }
        } else {
            val published = state.preview?.publication?.publicId != null
            val text = stringResource(R.string.journey_review_private_scope) +
                if (published) stringResource(R.string.journey_review_private_unpublish) else ""
            Text(text = text, color = SaltTheme.colors.subText, fontSize = 12.sp)
        }
        val preview = state.preview?.body?.takeIf { public && state.previewState == JourneyPreviewState.Ready }
        if (preview != null) JourneyTextAction(
            stringResource(R.string.journey_review_view_public) + if (open) " ▲" else " ▼"
        ) { open = !open }
        if (open && preview != null) {
            PublicPreview(doc = preview)
        }
    }
}

/** 展示服务端返回的公开内容 */
@Composable
private fun PublicPreview(doc: JsonObject) {
    val stops = doc.array("stops")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = doc.str("title").ifBlank { stringResource(R.string.journey_review_default_title) },
            color = SaltTheme.colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        doc.str("summary").takeIf { it.isNotEmpty() }?.let { body ->
            Text(text = body, color = SaltTheme.colors.subText, fontSize = 12.sp)
        }
        doc.str("text").takeIf { it.isNotBlank() }?.let { Text(it, color = SaltTheme.colors.text) }
        FlowRow { doc.array("media_ids").forEach { JourneyThumb(it.asString) } }
        if (stops.isEmpty()) {
            Text(
                text = stringResource(R.string.journey_review_preview_no_stops),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
            )
        }
        stops.forEachIndexed { index, element ->
            val stop = element.asJsonObject
            Text(
                text = "${index + 1}. ${stop.str("name")}",
                color = SaltTheme.colors.text,
                fontSize = 13.sp,
            )
            Text(
                text = stop.array("excerpt").joinToString(" …… ") { it.asJsonObject.str("text") },
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** 分段按钮 */
@Composable
private fun SegmentButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) SaltTheme.colors.background else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) SaltTheme.colors.text else SaltTheme.colors.subText,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/** 选择把内容放到哪个站点 */
@Composable
internal fun StopPickerDialog(
    title: String,
    stops: JsonArray,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = title)
        if (stops.size() == 0) {
            Text(
                text = stringResource(R.string.journey_review_no_stops_short),
                color = SaltTheme.colors.subText,
                fontSize = 13.sp,
                modifier = Modifier.outerPadding(),
            )
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            stops.forEachIndexed { index, element ->
                val stop = element.asJsonObject
                val name = stop.str("name").ifBlank { stringResource(R.string.journey_stop_pending_shop) }
                Box(
                    Modifier.fillMaxWidth().clickable { onPick(stop.str("id")) }
                        .heightIn(min = 48.dp).padding(horizontal = SaltTheme.dimens.padding, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text("${index + 1}. $name", color = SaltTheme.colors.text, fontSize = 15.sp)
                }
            }
        }
        JourneyTextAction(stringResource(R.string.action_cancel), color = SaltTheme.colors.subText, onClick = onDismiss)
    }
}

/** 确认框 */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = title)
        Text(
            text = message,
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = SaltTheme.dimens.padding),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SaltTheme.dimens.padding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineAction(text = stringResource(R.string.action_cancel), onClick = onDismiss)
            OutlineAction(text = confirm, onClick = onConfirm)
        }
    }
}

/** 选择店铺 搜索地图上已有的店 */
@Composable
internal fun JourneyShopDialog(
    stop: JsonObject,
    onMap: () -> Unit,
    onPick: (JourneyShop) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { SearchRepo(context) }
    val scope = rememberCoroutineScope()
    val stopName = stop.str("name")
    var query by remember { mutableStateOf(stopName.takeIf { it != JourneyDoc.PendingShop } ?: "") }
    var results by remember(stop) { mutableStateOf(stop.shopCandidates()) }
    var searching by remember { mutableStateOf(false) }
    var empty by remember { mutableStateOf(false) }
    GlassDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = stringResource(R.string.journey_review_choose_shop))
        Text(
            text = stringResource(R.string.journey_review_shop_hint),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = SaltTheme.dimens.padding),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SaltTheme.dimens.padding, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ReviewTextField(
                    value = query,
                    placeholder = stringResource(R.string.journey_review_shop_search),
                    onValueChange = { query = it },
                    singleLine = true,
                )
            }
            JourneyTextAction(stringResource(R.string.action_search), !searching && query.isNotBlank()) {
                searching = true
                scope.launch {
                    try {
                        results = repo.searchSite(query.trim(), null, 20).map { hit ->
                            JourneyShop(hit.name, hit.address.orEmpty(), hit.latitude, hit.longitude, hit.placeId)
                        }
                        empty = results.isEmpty()
                    } catch (error: java.io.IOException) {
                        android.widget.Toast.makeText(context, R.string.journey_error_network, android.widget.Toast.LENGTH_LONG).show()
                    } finally {
                        searching = false
                    }
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = SaltTheme.dimens.padding)) {
            results.forEach { shop ->
                Column(
                    Modifier.fillMaxWidth().clickable { onPick(shop) }.heightIn(min = 52.dp).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(shop.name, color = SaltTheme.colors.text, fontSize = 15.sp)
                    if (shop.address.isNotBlank()) Text(shop.address, color = SaltTheme.colors.subText, fontSize = 13.sp)
                }
            }
            if (empty) {
                Text(
                    text = stringResource(R.string.journey_review_shop_empty),
                    color = SaltTheme.colors.subText,
                    fontSize = 12.sp,
                )
            }
        }
        FlowRow(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(SaltTheme.dimens.padding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineAction(text = stringResource(R.string.journey_review_shop_manual), onClick = onMap)
            OutlineAction(text = stringResource(R.string.action_cancel), onClick = onDismiss)
        }
    }
}

private val MoodChoices = listOf("", "😊", "🥰", "😋", "😌", "🥹", "😴", "😐", "😢", "😤")

