package cc.dinnerparty.compose.ui.view.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.api.model.JourneyCenterSources
import java.time.LocalDate

/** 大概位置的来源文案 与 web 的 CENTER_SOURCE_LABEL 一致 */
@Composable
internal fun journeySourceLabel(source: String): String = stringResource(
    when (source) {
        JourneyCenterSources.Current -> R.string.journey_source_current
        JourneyCenterSources.Search -> R.string.journey_source_search
        JourneyCenterSources.Map -> R.string.journey_source_map
        JourneyCenterSources.Place -> R.string.journey_source_place
        else -> R.string.journey_source_manual
    }
)

/** 大概位置的显示文案 名称 · 来源 */
@Composable
internal fun journeyCenterLabel(center: JourneyCenter?): String {
    if (center == null) return stringResource(R.string.journey_compose_center_unset)
    val name = center.name.ifBlank { stringResource(R.string.journey_compose_center_unnamed) }
    return "$name · ${journeySourceLabel(center.source)}"
}

/** 单日文案 今天 / 月日 / 年月日 */
@Composable
internal fun journeyDayLabel(raw: String): String {
    val date = parseJourneyDay(raw) ?: return stringResource(R.string.journey_date_none)
    val today = LocalDate.now()
    return when {
        date == today -> stringResource(R.string.journey_date_today)
        date.year == today.year -> stringResource(
            R.string.journey_date_same_year,
            date.monthValue,
            date.dayOfMonth,
        )
        else -> stringResource(
            R.string.journey_date_other_year,
            date.year,
            date.monthValue,
            date.dayOfMonth,
        )
    }
}

/** 记录日期文案 单日或区间 */
@Composable
internal fun journeyRangeLabel(start: String, end: String): String {
    val first = parseJourneyDay(start)
    val last = parseJourneyDay(end)
    if (first == null || last == null || first == last) return journeyDayLabel(start)
    return stringResource(
        R.string.journey_date_range,
        journeyDayLabel(start),
        journeyDayLabel(end),
    )
}

/** 解析 YYYY-MM-DD，非法时返回 null */
internal fun parseJourneyDay(raw: String): LocalDate? =
    runCatching { LocalDate.parse(raw) }.getOrNull()
