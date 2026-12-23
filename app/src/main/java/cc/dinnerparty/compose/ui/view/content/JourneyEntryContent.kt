package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.ui.view.screen.JourneyMapMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cc.dinnerparty.compose.R
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.ItemDivider
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi

/** 日记入口的操作 */
class JourneyEntryOps(
    val mapMode: JourneyMapMode = JourneyMapMode(),
    /** 打开入口面板 未登录时由外部转去登录 */
    val onOpen: () -> Unit = {},
    /** 写日记 */
    val onComposer: () -> Unit = {},
    /** 日历 */
    val onCalendar: () -> Unit = {},
)

@OptIn(UnstableSaltUiApi::class)
@Composable
fun JourneyEntryContent(
    ops: JourneyEntryOps = JourneyEntryOps(),
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hint = stringResource(R.string.journey_entry_composer_hint)
    val failed = stringResource(R.string.journey_drafts_failed)
    val context = androidx.compose.ui.platform.LocalContext.current
    val draftHint by produceState(hint, context) {
        try {
            val count = JourneyRepo().unfinished().count
            if (count > 0) value = context.getString(R.string.journey_entry_composer_hint_drafts, count)
        } catch (error: java.io.IOException) {
            value = failed
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        EntryRow(
            icon = Icons.Outlined.EditNote,
            title = stringResource(R.string.journey_entry_composer),
            hint = draftHint,
            onClick = ops.onComposer,
        )
        ItemDivider()
        EntryRow(
            icon = Icons.Outlined.CalendarMonth,
            title = stringResource(R.string.journey_entry_calendar),
            hint = stringResource(R.string.journey_entry_calendar_hint),
            onClick = ops.onCalendar,
        )
        ItemDivider()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.journey_action_cancel),
                color = SaltTheme.colors.text,
                style = SaltTheme.textStyles.main,
            )
        }
    }
}

@Composable
private fun EntryRow(
    icon: ImageVector,
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = EntryPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(IconSize),
            tint = SaltTheme.colors.subText,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                color = SaltTheme.colors.text,
                style = SaltTheme.textStyles.main,
            )
            Text(
                text = hint,
                color = SaltTheme.colors.subText,
                style = SaltTheme.textStyles.sub,
            )
        }
    }
}

private val EntryPadding = 16.dp
private val IconSize = 22.dp
private val RowMinHeight = 64.dp
