package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

/**
 * 记录日期的选择弹窗 叠在写日记页之上
 * 单日与多日共用一份日历 多日时先选开始再选结束
 */
@Composable
fun JourneyDateDialog(
    visible: Boolean,
    startDate: String,
    endDate: String,
    multiDay: Boolean,
    onChange: (start: String, end: String, multiDay: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    OverlayDialog(visible = visible, onDismissRequest = onDismissRequest) {
        JourneyDatePanel(
            startDate = startDate,
            endDate = endDate,
            multiDay = multiDay,
            onChange = onChange,
            onClose = onDismissRequest,
        )
    }
}

/** 弹窗内容 顶栏 多日开关 日历与确定 */
@Composable
internal fun JourneyDatePanel(
    startDate: String,
    endDate: String,
    multiDay: Boolean,
    onChange: (start: String, end: String, multiDay: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val start = remember(startDate) { parseJourneyDay(startDate) ?: today }
    val end = remember(endDate, startDate) { parseJourneyDay(endDate) ?: start }

    // 改动先留在本地 点确定才提交 避免开关一按就关掉弹层
    var localStart by remember { mutableStateOf(start) }
    var localEnd by remember { mutableStateOf(end) }
    var localMulti by remember { mutableStateOf(multiDay) }
    var pickingEnd by remember { mutableStateOf(multiDay && end != start) }
    var month by remember {
        mutableStateOf(
            YearMonth.from(if (pickingEnd && multiDay) end else start)
        )
    }

    val active = if (localMulti && pickingEnd) localEnd else localStart

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = DatePanelMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.journey_date_title),
                modifier = Modifier.weight(1f),
                color = SaltTheme.colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .size(DateHeaderSize)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.place_card_close),
                    modifier = Modifier.size(18.dp),
                    tint = SaltTheme.colors.subText,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        MultiDayRow(
            checked = localMulti,
            onToggle = { next ->
                localMulti = next
                if (!next) localEnd = localStart
                pickingEnd = false
                month = YearMonth.from(localStart)
            },
        )

        Spacer(modifier = Modifier.height(12.dp))
        if (localMulti) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FieldChip(
                    label = stringResource(R.string.journey_date_start_multi),
                    value = journeyDayLabel(localStart.toString()),
                    selected = !pickingEnd,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickingEnd = false
                        month = YearMonth.from(localStart)
                    },
                )
                FieldChip(
                    label = stringResource(R.string.journey_date_end),
                    value = journeyDayLabel(localEnd.toString()),
                    selected = pickingEnd,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        pickingEnd = true
                        month = YearMonth.from(localEnd)
                    },
                )
            }
        } else {
            FieldChip(
                label = stringResource(R.string.journey_date_start),
                value = journeyDayLabel(localStart.toString()),
                selected = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = null,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        MonthGrid(
            month = month,
            selected = active,
            min = if (localMulti && pickingEnd) localStart else null,
            max = today,
            onMonthChange = { month = it },
            onSelect = { day ->
                if (localMulti && pickingEnd) {
                    localEnd = day
                } else {
                    localStart = day
                    localEnd = when {
                        !localMulti -> day
                        localEnd.isBefore(day) -> day
                        else -> localEnd
                    }
                }
            },
        )


        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = DateRowMinHeight)
                .clip(SaltTheme.shapes.small)
                .background(SaltTheme.colors.highlight)
                .clickable {
                    onChange(
                        localStart.toString(),
                        if (localMulti) localEnd.toString() else localStart.toString(),
                        localMulti,
                    )
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.journey_date_done),
                color = SaltTheme.colors.onHighlight,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** 多日范围开关 */
@Composable
private fun MultiDayRow(checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DateRowMinHeight)
            .clip(SaltTheme.shapes.small)
            .clickable { onToggle(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckMark(checked = checked)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.journey_date_multi),
            color = SaltTheme.colors.text,
            fontSize = 15.sp,
        )
    }
}

/** 自绘的勾选框 与卡片其它位置保持一致 */
@Composable
private fun CheckMark(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(CheckSize)
            .clip(SaltTheme.shapes.small)
            .then(
                if (checked) {
                    Modifier.background(SaltTheme.colors.highlight)
                } else {
                    Modifier.border(1.dp, SaltTheme.colors.stroke, SaltTheme.shapes.small)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Text(
                text = Checked,
                color = SaltTheme.colors.onHighlight,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** 起止日期的选中卡片 */
@Composable
private fun FieldChip(
    label: String,
    value: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: (() -> Unit)?,
) {
    val shape = SaltTheme.shapes.small
    Column(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) SaltTheme.colors.highlight else SaltTheme.colors.stroke,
                shape = shape,
            )
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = label, color = SaltTheme.colors.subText, fontSize = 12.sp)
        Text(
            text = value,
            color = SaltTheme.colors.text,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 一个月历网格 周一开头 超出上下限的日期不可选 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate?,
    min: LocalDate?,
    max: LocalDate?,
    onMonthChange: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val locale = Locale.getDefault()
    val head = month.atDay(1)
    val offset = (head.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val days = month.lengthOfMonth()
    val cells = ceil((offset + days) / 7.0).toInt() * 7

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Arrow("«") { onMonthChange(month.minusYears(1)) }
            Arrow("‹") { onMonthChange(month.minusMonths(1)) }
            Text(
                text = stringResource(
                    R.string.journey_calendar_month,
                    month.year,
                    month.monthValue,
                ),
                modifier = Modifier.weight(1f),
                color = SaltTheme.colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Arrow("›") { onMonthChange(month.plusMonths(1)) }
            Arrow("»") { onMonthChange(month.plusYears(1)) }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            WeekDays.forEach { day ->
                Text(
                    text = day.getDisplayName(TextStyle.NARROW, locale),
                    modifier = Modifier.weight(1f),
                    color = SaltTheme.colors.subText,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        var day = 1
        for (row in 0 until cells / 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (column in 0 until 7) {
                    val index = row * 7 + column
                    if (index < offset || day > days) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        continue
                    }
                    val date = month.atDay(day)
                    day++
                    DayCell(
                        modifier = Modifier.weight(1f),
                        date = date,
                        selected = date == selected,
                        enabled = (min == null || !date.isBefore(min)) &&
                            (max == null || !date.isAfter(max)),
                        onClick = { onSelect(date) },
                    )
                }
            }
        }
    }
}

/** 翻月与翻年按钮 */
@Composable
private fun Arrow(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ArrowSize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, color = SaltTheme.colors.subText, fontSize = 16.sp)
    }
}

/** 单个日期格 */
@Composable
private fun DayCell(
    modifier: Modifier,
    date: LocalDate,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.background(SaltTheme.colors.highlight)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            color = when {
                selected -> SaltTheme.colors.onHighlight
                enabled -> SaltTheme.colors.text
                else -> SaltTheme.colors.subText
            },
            fontSize = 13.sp,
        )
    }
}

private const val Checked = "✓"

/** 周标题顺序 周一起 */
private val WeekDays = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
)
private val DatePanelMaxHeight = 560.dp
private val DateHeaderSize = 24.dp
private val DateRowMinHeight = 48.dp
private val CheckSize = 18.dp
private val ArrowSize = 28.dp
