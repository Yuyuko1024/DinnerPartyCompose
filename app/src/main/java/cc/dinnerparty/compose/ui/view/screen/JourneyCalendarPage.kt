package cc.dinnerparty.compose.ui.view.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.ui.view.content.journeyDayLabel
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import java.time.LocalDate
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import cc.dinnerparty.compose.data.repo.ShareDraftRepo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyMonth
import cc.dinnerparty.compose.api.model.JourneyRow
import cc.dinnerparty.compose.data.repo.JourneyRepo
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.YearMonth

class JourneyCalendarActions(
    val userId: String? = null,
    val onShare: (String) -> Unit = {},
    val onMaterial: suspend (String) -> Unit = {},
    val onReview: suspend (String) -> Unit = {},
    val onDetail: (String) -> Unit = {},
    val onEdit: suspend (String, Boolean) -> Unit = { _, _ -> },
    val mapMode: JourneyMapMode = JourneyMapMode(),
    val onWrite: (String) -> Unit = {},
    val onBlank: (String) -> Unit = {},
    val onDrafts: () -> Unit = {},
    val onJob: (String) -> Unit = {},
    val onGenerated: suspend (String) -> Unit = {},
)

@Composable
internal fun JourneyCalendarPage(onBack: () -> Unit, actions: JourneyCalendarActions) {
    val context = LocalContext.current
    val repo = remember { JourneyRepo() }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toString()
    var monthKey by rememberSaveable { mutableStateOf(today.take(7)) }
    val month = YearMonth.parse(monthKey)
    var day by rememberSaveable { mutableStateOf(today) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var calendar by remember(month) { mutableStateOf<JourneyMonth?>(null) }
    var results by remember(query, filter) { mutableStateOf(emptyList<JourneyRow>()) }
    var failure by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(false) }
    var selected by remember(day, month, query, filter, manage) { mutableStateOf(emptySet<String>()) }
    var deleting by remember { mutableStateOf(emptyList<JourneyRow>()) }
    val searching = query.isNotBlank() || filter.isNotEmpty()
    val rows = if (searching) results else calendar?.entries.orEmpty().filter { it.covers(day) }
    val list = rememberLazyListState()
    val loadError = stringResource(R.string.journey_error_network)
    LaunchedEffect(month, query, filter, refresh) {
        loading = true
        failure = null
        try {
            if (searching) {
                delay(300)
                results = repo.search(query.trim(), filter)
            } else calendar = repo.month(month)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            failure = error.localizedMessage ?: loadError
        } finally {
            loading = false
        }
    }
    fun back() {
        when {
            busy -> return
            manage -> manage = false
            else -> onBack()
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
                failure = error.localizedMessage ?: loadError
            } finally {
                busy = false
            }
        }
    }
    BackHandler { back() }
    Column(
        Modifier.fillMaxSize().background(SaltTheme.colors.background).systemBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JourneyHeader(stringResource(R.string.journey_entry_calendar), if (busy) null else ::back) {
            JourneyTextAction(stringResource(if (manage) R.string.journey_done else R.string.journey_manage), !busy) {
                manage = !manage
            }
        }
        if (busy || loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = SaltTheme.colors.highlight)
        failure?.let {
            Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = SaltTheme.colors.error)
            JourneyTextAction(stringResource(R.string.journey_reload)) { refresh++ }
        }
        val targetDay = if (searching || day.isBlank()) today else day
        val writable = !busy && targetDay <= today
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).widthIn(max = 660.dp).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DraftChip(calendar?.unfinished) { if (!busy) actions.onDrafts() }
            }
            item {
                CalendarSearch(query, filter, { query = it.take(100) }, { filter = it })
            }
            if (!searching) {
                item {
                    MonthNav(month) {
                        day = ""
                        monthKey = it.toString()
                    }
                }
                item { MonthGrid(month, calendar, day) { day = if (it == day) "" else it } }
            }
            item {
                val label = when {
                    searching -> stringResource(R.string.journey_matches, rows.size)
                    day.isNotEmpty() -> stringResource(R.string.journey_day_entries, journeyDayLabel(day))
                    else -> stringResource(R.string.journey_month_entries, month.monthValue)
                }
                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = SaltTheme.colors.text)
            }
            if (rows.isEmpty() && !loading && failure == null) {
                item {
                    val canCreate = !searching && !manage && day.isNotBlank() && writable
                    Column(
                        Modifier.fillMaxWidth().border(1.dp, SaltTheme.colors.stroke, RoundedCornerShape(20.dp))
                            .padding(vertical = 22.dp, horizontal = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(if (canCreate) R.string.journey_record_day else R.string.journey_calendar_empty),
                            color = SaltTheme.colors.text, fontWeight = FontWeight.Medium)
                        if (canCreate) Box(Modifier.widthIn(max = 220.dp)) { WriteActions(targetDay, actions, writable) }
                    }
                }
            }
            items(rows, key = { it.id }) { row ->
                val range = journeyRangeLabel(row.start.orEmpty(), row.end.orEmpty())
                val count = stringResource(R.string.journey_stop_total, row.stopCount ?: 0)
                val places = row.places.orEmpty().filter { it.isNotBlank() }
                    .joinToString(stringResource(R.string.journey_place_separator))
                val caption = if (places.isEmpty()) "$range · $count" else "$range · $count · $places"
                fun toggle() {
                    selected = if (row.id in selected) selected - row.id else selected + row.id
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (manage) {
                        androidx.compose.material3.Checkbox(
                            checked = row.id in selected, onCheckedChange = { toggle() }, enabled = !busy,
                            colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = SaltTheme.colors.highlight),
                        )
                    }
                    JourneyRowCard(row, caption, !busy) {
                        if (manage) toggle() else actions.onDetail(row.id)
                    }
                }
            }
        }
        HorizontalDivider(color = SaltTheme.colors.stroke, thickness = 0.5.dp)
        Box(Modifier.widthIn(max = 660.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            if (manage) {
                JourneyButton(stringResource(R.string.journey_delete_selected, selected.size), selected.isNotEmpty() && !busy) {
                    deleting = rows.filter { it.id in selected }
                }
            } else WriteActions(targetDay, actions, writable)
        }
    }
    if (deleting.isNotEmpty()) {
        YesNoContentDialog(
            title = stringResource(R.string.journey_delete_entries, deleting.size),
            confirmText = stringResource(R.string.journey_delete),
            onDismissRequest = { deleting = emptyList() },
            onConfirm = {
                val snapshot = deleting
                deleting = emptyList()
                perform {
                    val errors = mutableListOf<String>()
                    for (row in snapshot) {
                        try {
                            repo.deleteEntry(row.id, requireNotNull(row.revision))
                            ShareDraftRepo(context, actions.userId, row.id).remove()
                            selected = selected - row.id
                            results = results.filterNot { it.id == row.id }
                            calendar = calendar?.let { page -> page.copy(entries = page.entries.filterNot { it.id == row.id }) }
                        } catch (error: java.io.IOException) {
                            errors.add("${row.title} · ${error.localizedMessage}")
                        }
                    }
                    if (errors.isEmpty()) refresh++ else failure = errors.joinToString("\n")
                }
            },
        ) { Text(stringResource(R.string.journey_delete_warning), color = SaltTheme.colors.text) }
    }
}

internal fun JourneyRow.covers(day: String): Boolean =
    day.isEmpty() || day >= start.orEmpty() && day <= (end ?: start).orEmpty()

@Composable
private fun WriteActions(day: String, actions: JourneyCalendarActions, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        JourneyButton(stringResource(R.string.journey_entry_composer), enabled) { actions.onWrite(day) }
        JourneyButton(stringResource(R.string.journey_blank), enabled, filled = false) { actions.onBlank(day) }
    }
}
