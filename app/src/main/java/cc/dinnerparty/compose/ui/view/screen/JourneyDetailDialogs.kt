package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.JourneyRevision
import cc.dinnerparty.compose.data.journey.JourneyDoc
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import com.moriafly.salt.ui.SaltTheme
import okhttp3.HttpUrl.Companion.toHttpUrl

internal enum class DetailAction(val label: Int) {
    History(R.string.journey_history),
    Copy(R.string.journey_copy),
    Link(R.string.journey_copy_link),
    Withdraw(R.string.journey_withdraw),
    Publish(R.string.journey_make_public),
    Delete(R.string.journey_delete_one),
    Restore(R.string.journey_restore),
}

internal fun JourneyEntry.menuActions() = buildList {
    add(DetailAction.History)
    add(DetailAction.Copy)
    if (visibility == JourneyDoc.Public) {
        add(DetailAction.Link)
        add(DetailAction.Withdraw)
    } else {
        add(DetailAction.Publish)
    }
    add(DetailAction.Delete)
}

internal fun JourneyEntry.publicLink(): String? {
    if (visibility != JourneyDoc.Public) return null
    val publicId = publication?.publicId?.takeIf { it.isNotBlank() } ?: return null
    return "https://www.dinnerparty.cc/".toHttpUrl().newBuilder()
        .addQueryParameter("diary", publicId).build().toString()
}

@Composable
internal fun JourneyMoreSheet(
    entry: JourneyEntry,
    dismiss: () -> Unit,
    choose: (DetailAction) -> Unit,
) {
    OverlayDialog(visible = true, onDismissRequest = dismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.action_more), Modifier.padding(bottom = 10.dp), fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.text)
            entry.menuActions().forEach { option ->
                val enabled = when (option) {
                    DetailAction.Link -> !entry.publication?.publicId.isNullOrBlank()
                    DetailAction.Withdraw -> entry.publication?.version != null
                    else -> true
                }
                SheetChoice(stringResource(option.label), danger = option == DetailAction.Delete, enabled = enabled) {
                    choose(option)
                }
            }
            Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = dismiss).heightIn(min = 50.dp),
                contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.action_cancel), color = SaltTheme.colors.subText, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun SheetChoice(
    label: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = SaltTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape)
            .background(colors.subBackground).border(1.dp, colors.stroke, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 16.sp, textAlign = TextAlign.Center,
            color = when {
                danger -> colors.error
                !enabled -> colors.subText
                else -> colors.text
            })
    }
}

@Composable
internal fun JourneyHistory(
    entry: JourneyEntry,
    versions: List<JourneyRevision>,
    dismiss: () -> Unit,
    restore: (Int) -> Unit,
) {
    OverlayDialog(visible = true, onDismissRequest = dismiss) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.journey_history), color = SaltTheme.colors.text, fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.journey_restore_hint), color = SaltTheme.colors.subText, fontSize = 14.sp)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                versions.forEach { version ->
                    val current = version.revision == entry.revision
                    val time = version.createdAt.take(16).replace('T', ' ')
                    val label = stringResource(R.string.journey_version_label, version.revision, time)
                    val suffix = if (current) " · " + stringResource(R.string.journey_current_version) else ""
                    SheetChoice(label + suffix, enabled = !current) { restore(version.revision) }
                }
            }
            JourneyButton(stringResource(R.string.action_cancel), filled = false, onClick = dismiss)
        }
    }
}

@Composable
internal fun JourneyPrompt(
    action: DetailAction,
    revision: Int,
    dismiss: () -> Unit,
    confirm: () -> Unit,
) {
    val message = when (action) {
        DetailAction.Delete -> stringResource(R.string.journey_delete_warning)
        DetailAction.Withdraw -> stringResource(R.string.journey_withdraw_warning)
        DetailAction.Restore -> stringResource(R.string.journey_restore_warning, revision)
        else -> return
    }
    YesNoContentDialog(
        title = stringResource(action.label),
        confirmText = stringResource(action.label),
        onDismissRequest = dismiss,
        onConfirm = confirm,
    ) {
        Text(message, color = SaltTheme.colors.text)
    }
}
