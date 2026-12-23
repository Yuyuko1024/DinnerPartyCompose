package cc.dinnerparty.compose.ui.view.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyRow
import cc.dinnerparty.compose.data.journey.JourneyDoc
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun JourneyDraftsPage(onBack: () -> Unit, actions: JourneyCalendarActions) {
    val repo = remember { JourneyRepo() }
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JourneyRow>?>(null) }
    var removing by remember { mutableStateOf<JourneyRow?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val failed = stringResource(R.string.journey_drafts_failed)
    LaunchedEffect(refresh) {
        try {
            val list = repo.unfinished()
            rows = list.review + list.generating + list.material + list.editing
        } catch (error: java.io.IOException) {
            failure = error.localizedMessage ?: failed
        }
    }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = null
        scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failure = error.localizedMessage ?: failed
            } finally {
                busy = false
            }
        }
    }
    BackHandler { if (!busy) onBack() }
    Column(
        Modifier.fillMaxSize().background(SaltTheme.colors.background).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val title = stringResource(R.string.journey_drafts) + (rows?.let { " · ${it.size}" } ?: "")
        JourneyHeader(title, onBack.takeUnless { busy })
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = SaltTheme.colors.highlight)
        if (failure != null) {
            Text(failure.orEmpty(), Modifier.padding(12.dp), color = SaltTheme.colors.error)
            JourneyTextAction(stringResource(R.string.journey_reload)) {
                failure = null
                refresh++
            }
        }
        val drafts = rows
        if (drafts == null && failure == null) {
            CircularProgressIndicator(Modifier.padding(24.dp), color = SaltTheme.colors.highlight)
        }
        if (drafts?.isEmpty() == true) {
            Text(stringResource(R.string.journey_drafts_empty), Modifier.padding(32.dp), color = SaltTheme.colors.subText)
        }
        LazyColumn(
            Modifier.widthIn(max = 660.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(drafts.orEmpty(), key = { "${it.kind}/${it.id}" }) { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        JourneyRowCard(row, draftCaption(row), !busy) {
                            perform {
                                when (row.kind) {
                                    "material" -> actions.onMaterial(row.id)
                                    "generating" -> actions.onJob(requireNotNull(row.jobId))
                                    else -> actions.onReview(row.id)
                                }
                            }
                        }
                    }
                    if (row.kind != "generating") {
                        IconButton(onClick = { removing = row }, enabled = !busy && row.revision != null,
                            modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.journey_discard_label, row.title),
                                Modifier.size(20.dp), tint = SaltTheme.colors.subText)
                        }
                    }
                }
            }
        }
    }
    removing?.let { row ->
        YesNoContentDialog(
            title = stringResource(R.string.journey_discard_title),
            confirmText = stringResource(R.string.journey_delete),
            onDismissRequest = { removing = null },
            onConfirm = {
                removing = null
                perform {
                    val version = requireNotNull(row.revision)
                    if (row.kind == "material") repo.deleteCompose(row.id, version)
                    else repo.deleteDraft(row.id, version)
                    rows = rows.orEmpty().filterNot { it == row }
                    refresh++
                }
            },
        ) {
            Text(stringResource(R.string.journey_discard_body, row.title), color = SaltTheme.colors.text)
        }
    }
}

@Composable
private fun draftCaption(row: JourneyRow): String {
    val range = journeyRangeLabel(row.start.orEmpty(), row.end.orEmpty())
    val status = when (row.kind) {
        "review" -> R.string.journey_waiting_review
        "material" -> R.string.journey_material
        "generating" -> if (row.jobStatus == "queued") R.string.journey_queued else R.string.journey_generating
        else -> R.string.journey_editing
    }
    val count = if (row.kind == "material" || row.kind == "generating") {
        stringResource(R.string.journey_photo_total, row.mediaCount ?: 0)
    } else stringResource(R.string.journey_stop_total, row.stopCount ?: 0)
    val pending = row.pending ?: 0
    val caption = "${stringResource(status)} · $range · $count"
    return when {
        row.failed == true -> caption + "\n" + (row.error?.ifBlank { null } ?: stringResource(R.string.journey_job_failed))
        row.newerThanReview == true -> caption + "\n" + stringResource(R.string.journey_newer_material)
        row.kind == "review" && pending > 0 -> caption + stringResource(R.string.journey_review_summary_pending, pending)
        else -> caption
    }
}

@Composable
internal fun JourneyRowCard(row: JourneyRow, caption: String, enabled: Boolean, onOpen: () -> Unit) {
    val colors = SaltTheme.colors
    val draft = row.kind != null
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(colors.subBackground).border(1.dp, colors.stroke, shape)
            .clickable(enabled = enabled, onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(colors.highlight.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (draft) {
                Icon(Icons.Outlined.Edit, null, Modifier.size(22.dp), tint = colors.highlight)
            } else {
                Text("✦", Modifier.clearAndSetSemantics {}, fontSize = 20.sp, color = colors.highlight)
            }
            row.coverMediaId?.takeIf { it.isNotBlank() }?.let { id ->
                AsyncImage(journeyImage(id), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(row.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.text,
                maxLines = if (draft) 2 else 1, overflow = TextOverflow.Ellipsis)
            Text(caption, fontSize = 13.sp, lineHeight = 19.sp, color = colors.subText,
                maxLines = if (draft) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
        }
        when {
            draft -> Text(stringResource(R.string.journey_continue), color = colors.highlight,
                fontSize = 14.sp, fontWeight = FontWeight.Medium)
            row.publicOutdated == true -> JourneyBadge(stringResource(R.string.journey_public_pending), colors.error)
            row.visibility == JourneyDoc.Public -> JourneyBadge(stringResource(R.string.journey_review_public), colors.highlight)
            else -> JourneyBadge(stringResource(R.string.journey_review_private), colors.subText)
        }
    }
}
