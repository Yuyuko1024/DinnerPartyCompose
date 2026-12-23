package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyMonth
import cc.dinnerparty.compose.ui.view.component.GlassDialog
import com.moriafly.salt.ui.SaltTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as DateStyle
import java.util.Locale

@Composable
internal fun DraftChip(count: Int?, onClick: () -> Unit) {
    val colors = SaltTheme.colors
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.journey_drafts) + (count?.let { " · $it" } ?: ""),
            Modifier.background(colors.highlight.copy(alpha = 0.09f), CircleShape)
                .border(1.dp, colors.highlight.copy(alpha = 0.7f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun CalendarSearch(query: String, filter: String, change: (String) -> Unit, select: (String) -> Unit) {
    val colors = SaltTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).background(colors.subBackground, shape)
                .border(1.dp, colors.stroke, shape).padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = query, onValueChange = change, singleLine = true,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                textStyle = TextStyle(fontSize = 15.sp, color = colors.text),
                cursorBrush = SolidColor(colors.highlight),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(stringResource(R.string.journey_calendar_search), color = colors.subText, fontSize = 15.sp)
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) IconButton(onClick = { change("") }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.journey_clear_search), tint = colors.subText)
            }
        }
        Row(
            Modifier.fillMaxWidth().selectableGroup().background(colors.subBackground, shape)
                .border(1.dp, colors.stroke, shape).padding(4.dp),
        ) {
            val choices = listOf("" to R.string.journey_filter_all, "public" to R.string.journey_review_public,
                "private" to R.string.journey_review_private)
            choices.forEach { (value, label) ->
                val active = filter == value
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (active) colors.background else Color.Transparent)
                        .selectable(active, role = Role.Tab, onClick = { select(value) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(label), fontWeight = FontWeight.Medium, fontSize = 15.sp,
                        color = if (active) colors.highlight else colors.text)
                }
            }
        }
    }
}

@Composable
internal fun MonthNav(month: YearMonth, pick: (YearMonth) -> Unit) {
    val colors = SaltTheme.colors
    var picker by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MonthArrow(false) { pick(month.minusMonths(1)) }
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).background(colors.subBackground)
                .border(1.dp, colors.stroke, shape).clickable { picker = true }.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.journey_calendar_month, month.year, month.monthValue),
                Modifier.padding(horizontal = 22.dp), color = colors.text, fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Icon(Icons.Outlined.CalendarMonth, null, Modifier.align(Alignment.CenterEnd).size(20.dp), colors.text)
        }
        MonthArrow(true) { pick(month.plusMonths(1)) }
    }
    if (picker) {
        var year by remember { mutableIntStateOf(month.year) }
        GlassDialog(onDismissRequest = { picker = false }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                MonthArrow(false) { year-- }
                Text(year.toString(), color = colors.text, fontWeight = FontWeight.SemiBold)
                MonthArrow(true) { year++ }
            }
            repeat(4) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(3) { col ->
                        val number = row * 3 + col + 1
                        val target = YearMonth.of(year, number)
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).clickable {
                            pick(target)
                            picker = false
                        }, contentAlignment = Alignment.Center) {
                            Text(target.month.getDisplayName(DateStyle.SHORT, Locale.getDefault()),
                                color = if (target == month) colors.highlight else colors.text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthArrow(next: Boolean, onClick: () -> Unit) {
    val colors = SaltTheme.colors
    IconButton(onClick, Modifier.size(48.dp).background(colors.subBackground, CircleShape).border(1.dp, colors.stroke, CircleShape)) {
        Icon(if (next) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
            stringResource(if (next) R.string.journey_next else R.string.journey_previous), tint = colors.text)
    }
}

@Composable
internal fun MonthGrid(month: YearMonth, page: JourneyMonth?, selected: String, select: (String) -> Unit) {
    val lead = month.atDay(1).dayOfWeek.value % 7
    val today = LocalDate.now().toString()
    val colors = SaltTheme.colors
    val shape = RoundedCornerShape(9.dp)
    val gap = Arrangement.spacedBy(4.dp)
    Column(verticalArrangement = gap) {
        Row(horizontalArrangement = gap) {
            repeat(7) { index ->
                val weekday = DayOfWeek.of((index + 6) % 7 + 1)
                Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.Center) {
                    Text(weekday.getDisplayName(DateStyle.NARROW, Locale.getDefault()), color = colors.subText, fontSize = 13.sp)
                }
            }
        }
        repeat((lead + month.lengthOfMonth() + 6) / 7) { week ->
            Row(horizontalArrangement = gap) {
                repeat(7) { col ->
                    val number = week * 7 + col - lead + 1
                    if (number !in 1..month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = month.atDay(number).toString()
                        val count = page?.entries.orEmpty().count { it.covers(date) }
                        val active = selected == date
                        val draft = date in page?.draftDates.orEmpty()
                        val border = if (active || date == today) colors.highlight else colors.stroke
                        val fill = if (active) colors.highlight.copy(alpha = 0.12f) else colors.subBackground
                        Column(
                            Modifier.weight(1f).heightIn(min = 50.dp).clip(shape).background(fill)
                                .border(1.dp, border, shape).selectable(active) { select(date) }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(number.toString(), color = if (active) colors.highlight else colors.text,
                                fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                            if (count > 0 || draft) {
                                Text(if (count > 0) stringResource(R.string.journey_entry_total, count) else stringResource(R.string.journey_draft),
                                    fontSize = 11.sp, lineHeight = 15.sp, color = colors.highlight)
                            }
                        }
                    }
                }
            }
        }
    }
}
