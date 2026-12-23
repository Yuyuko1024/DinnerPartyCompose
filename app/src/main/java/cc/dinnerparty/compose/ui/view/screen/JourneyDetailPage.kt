package cc.dinnerparty.compose.ui.view.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.JourneyRevision
import cc.dinnerparty.compose.data.journey.*
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.ui.view.component.blockTouch
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import cc.dinnerparty.compose.data.repo.ShareDraftRepo
import com.google.gson.JsonObject
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private sealed interface DetailDialog {
    data object More : DetailDialog
    data class History(val versions: List<JourneyRevision>) : DetailDialog
    data class Confirm(val action: DetailAction, val revision: Int = 0) : DetailDialog
}

@Composable
internal fun JourneyDetailPage(entryId: String, onBack: () -> Unit, actions: JourneyCalendarActions) {
    val repo = remember { JourneyRepo() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val mode = actions.mapMode
    val colors = SaltTheme.colors
    val list = rememberLazyListState()
    var entry by remember(entryId) { mutableStateOf<JourneyEntry?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var dialog by remember(entryId) { mutableStateOf<DetailDialog?>(null) }
    var original by rememberSaveable(entryId) { mutableStateOf(false) }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = null
        scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failure = (error as? ApiException)?.serverMessage ?: context.getString(R.string.journey_error_network)
            } finally {
                busy = false
            }
        }
    }
    fun reload() = run { entry = repo.entry(entryId) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (mode.title == null && dialog == null) reload()
    }
    DisposableEffect(mode) { onDispose { mode.close() } }
    if (mode.title != null) {
        BackHandler { mode.close() }
        return
    }
    BackHandler { if (!busy) onBack() }
    val saved = entry
    Column(
        Modifier.fillMaxSize().blockTouch().background(colors.background).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JourneyHeader(stringResource(R.string.journey_entry_title), onBack.takeUnless { busy }) {
            JourneyTextAction(stringResource(R.string.action_more), enabled = saved != null && !busy) {
                dialog = DetailDialog.More
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.highlight)
        failure?.let {
            Text(it, Modifier.padding(16.dp), color = colors.error)
            OutlineAction(stringResource(R.string.journey_reload)) { reload() }
        }
        if (saved == null) return@Column
        val doc = saved.document
        val title = doc.str("title")
        val stops = doc.array("stops").map { it.asJsonObject }
        val points = remember(doc) { doc.journeyPoints() }
        val source = doc.objOrNull("source_input")?.str("text").orEmpty()
        val assigned = stops.flatMap { it.stopMediaIds() }.toSet()
        val photos = doc.array("entry_media_ids").map { it.asString }.filterNot { it in assigned }
        LazyColumn(
            state = list,
            modifier = Modifier.widthIn(max = 660.dp).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EntryHeading(saved) { run { actions.onEdit(entryId, true) } }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            JourneyButton(stringResource(R.string.journey_modify), !busy) {
                                run { actions.onEdit(entryId, false) }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            JourneyButton(stringResource(R.string.journey_detail_map),
                                enabled = !busy && points.isNotEmpty(), filled = false) {
                                mode.show(title, points)
                            }
                        }
                    }
                    JourneyButton(stringResource(R.string.journey_share), enabled = !busy, filled = false) {
                        actions.onShare(entryId)
                    }
                }
            }
            itemsIndexed(stops) { index, stop ->
                EntryStop(index, stop) { id -> if (!busy) mode.show(title, emptyList(), id) }
            }
            if (stops.isEmpty()) item {
                Text(stringResource(R.string.journey_review_no_stops_short), color = colors.subText)
            }
            if (photos.isNotEmpty()) item { EntryPhotos(photos) }
            if (source.isNotBlank()) item {
                val shape = RoundedCornerShape(18.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(colors.subBackground)
                    .border(1.dp, colors.stroke, shape).clickable { original = !original }.padding(16.dp)) {
                    Text((if (original) "▼ " else "▶ ") + stringResource(R.string.journey_original),
                        color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    if (original) Text(source, Modifier.padding(top = 10.dp), color = colors.text, lineHeight = 24.sp)
                }
            }
        }
    }
    if (saved == null) return
    fun dismiss() { dialog = null }
    fun notify(label: Int) = Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
    fun copyLink() {
        val link = saved.publicLink()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        if (link == null || clipboard == null) {
            notify(R.string.journey_link_failed)
            return
        }
        try {
            clipboard.setPrimaryClip(ClipData.newPlainText(saved.document.str("title"), link))
            notify(R.string.journey_link_done)
        } catch (error: SecurityException) {
            notify(R.string.journey_link_failed)
        }
    }
    fun choose(action: DetailAction) {
        dismiss()
        when (action) {
            DetailAction.History -> run { dialog = DetailDialog.History(repo.revisions(entryId)) }
            DetailAction.Copy -> run {
                val copy = repo.copyEntry(saved.document)
                notify(R.string.journey_copy_done)
                actions.onDetail(copy.id)
            }
            DetailAction.Link -> copyLink()
            DetailAction.Publish -> run { actions.onEdit(entryId, true) }
            DetailAction.Withdraw, DetailAction.Delete -> dialog = DetailDialog.Confirm(action)
            DetailAction.Restore -> error("Select a revision first")
        }
    }
    fun confirm(prompt: DetailDialog.Confirm) {
        dismiss()
        run {
            when (prompt.action) {
                DetailAction.Delete -> {
                    repo.deleteEntry(entryId, saved.revision)
                    ShareDraftRepo(context, actions.userId, entryId).remove()
                    notify(R.string.journey_deleted)
                    onBack()
                }
                DetailAction.Withdraw -> {
                    repo.withdraw(entryId, requireNotNull(saved.publication?.version))
                    entry = saved.copy(visibility = JourneyDoc.Private, publication = null)
                    notify(R.string.journey_withdrawn)
                    entry = repo.entry(entryId)
                }
                DetailAction.Restore -> {
                    val restored = repo.restore(entryId, prompt.revision, saved.revision)
                    entry = restored.copy(visibility = saved.visibility, publication = saved.publication?.copy(outdated = true))
                    notify(R.string.journey_restored)
                    entry = repo.entry(entryId)
                }
                else -> error("Invalid diary confirmation")
            }
        }
    }
    when (val current = dialog) {
        DetailDialog.More -> JourneyMoreSheet(saved, ::dismiss, ::choose)
        is DetailDialog.History -> JourneyHistory(saved, current.versions, ::dismiss) { revision ->
            dialog = DetailDialog.Confirm(DetailAction.Restore, revision)
        }
        is DetailDialog.Confirm -> JourneyPrompt(current.action, current.revision, ::dismiss) { confirm(current) }
        null -> Unit
    }
}

@Composable
private fun EntryHeading(entry: JourneyEntry, onUpdate: () -> Unit) {
    val doc = entry.document
    val colors = SaltTheme.colors
    val public = entry.visibility == JourneyDoc.Public
    val publication = entry.publication
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(doc.str("title"), color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val range = journeyRangeLabel(doc.str("start_date"), doc.str("end_date"))
        val count = stringResource(R.string.journey_stop_total, doc.array("stops").size())
        Text("$range · $count", color = colors.subText, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            JourneyBadge(
                stringResource(if (public) R.string.journey_published else R.string.journey_private_only),
                if (public) colors.highlight else colors.subText,
            )
            if (public) Text(stringResource(R.string.journey_linked, publication?.linkedPlaces ?: 0),
                color = colors.text, fontSize = 14.sp)
        }
        if (public && publication?.outdated == true) {
            Text(stringResource(R.string.journey_outdated), color = colors.subText)
            OutlineAction(stringResource(R.string.journey_update_public), onClick = onUpdate)
        }
        doc.str("summary").takeIf { it.isNotBlank() }?.let {
            Text(it, color = colors.text, fontSize = 16.sp, lineHeight = 25.sp)
        }
    }
}

@Composable
private fun EntryStop(index: Int, stop: JsonObject, onPlace: (Long) -> Unit) {
    val colors = SaltTheme.colors
    ReviewCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}. ${stop.str("name")}", Modifier.weight(1f), color = colors.text,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (!stop.located()) Text(stringResource(R.string.journey_stop_badge_unlocated), color = colors.subText)
        }
        listOf(stop.stopText(), stop.str("note")).map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach {
            Text(it, color = colors.text, fontSize = 15.sp, lineHeight = 24.sp)
        }
        EntryPhotos(stop.stopMediaIds())
        stop.str("place_id").toLongOrNull()?.let { id ->
            OutlineAction(stringResource(R.string.journey_show_place)) { onPlace(id) }
        }
    }
}

@Composable
private fun EntryPhotos(photos: List<String>) {
    if (photos.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEach { JourneyThumb(it) }
    }
}
