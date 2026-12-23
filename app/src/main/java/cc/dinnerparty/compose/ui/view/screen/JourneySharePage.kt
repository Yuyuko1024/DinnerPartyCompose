package cc.dinnerparty.compose.ui.view.screen

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.journey.*
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.ui.view.component.blockTouch
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import cc.dinnerparty.compose.ui.viewmodel.JourneyShareViewModel
import com.moriafly.salt.ui.SaltTheme

@Composable
internal fun JourneySharePage(entryId: String, userId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm = viewModel<JourneyShareViewModel>(key = "$userId/$entryId") {
        JourneyShareViewModel(app, userId, entryId)
    }
    val colors = SaltTheme.colors
    val draft = vm.draft
    val result = draft.result
    val options = draft.options
    Column(
        Modifier.fillMaxSize().blockTouch().background(colors.background).systemBarsPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JourneyHeader(stringResource(R.string.journey_share), onBack)
        if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.highlight)
        vm.failure?.let {
            Text(it, Modifier.padding(12.dp), color = colors.error)
            if (vm.revision == 0) OutlineAction(stringResource(R.string.journey_reload), !vm.busy, vm::load)
        }
        if (vm.revision == 0) return@Column
        Column(
            Modifier.widthIn(max = 660.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReviewCard {
                ShareLabel(R.string.share_scope)
                if (vm.visited.isEmpty()) Text(stringResource(R.string.share_none), color = colors.subText)
                vm.visited.forEach { (id, name) ->
                    ShareCheck(name, id in options.ids, !vm.busy) { checked ->
                        val ids = vm.visited.keys.filter { if (it == id) checked else it in options.ids }
                        vm.change(draft.copy(options = options.copy(ids = ids)))
                    }
                }
                ShareCheck(stringResource(R.string.share_notes), options.notes, !vm.busy) {
                    vm.change(draft.copy(options = options.copy(notes = it)))
                }
                ShareCheck(stringResource(R.string.share_expenses), options.expenses, !vm.busy) {
                    vm.change(draft.copy(options = options.copy(expenses = it)))
                }
                if (options.ids.any { it in vm.privatePhotos }) {
                    Text(stringResource(R.string.share_photo_notice), color = colors.subText, fontSize = 13.sp)
                }
            }
            PostEditor(vm)
            if (result != null) {
                val date = journeyRangeLabel(result.cover.start, result.cover.end)
                LaunchedEffect(date) { vm.redraw(date) }
                if (!draft.blocked(vm.revision)) {
                    SharePictures(vm, result.cover)
                    ShareDelivery(vm, result.cover.title)
                }
            }
        }
    }
}

@Composable
internal fun ShareLabel(label: Int) {
    Text(stringResource(label), color = SaltTheme.colors.subText, fontSize = 13.sp,
        fontWeight = FontWeight.Medium, modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
internal fun ShareCheck(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    val colors = SaltTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(SaltTheme.shapes.small)
        .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = change),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled, colors = CheckboxDefaults.colors(
            checkedColor = colors.highlight, checkmarkColor = colors.onHighlight, uncheckedColor = colors.subText))
        Text(label, fontSize = 15.sp, color = if (enabled) colors.text else colors.subText)
    }
}

@Composable
internal fun ShareSelect(label: Int, entries: List<String>, selected: Int, select: (Int) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val colors = SaltTheme.colors
    var expanded by remember { mutableStateOf(false) }
    ReviewFieldLine(stringResource(label)) {
        Box {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                .background(colors.background).border(1.dp, colors.stroke, shape)
                .clickable(role = Role.DropdownList) { expanded = true }.padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(entries[selected], Modifier.weight(1f), fontSize = 14.sp, color = colors.text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(18.dp), tint = colors.subText)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
                containerColor = colors.subBackground, shape = shape) {
                entries.forEachIndexed { index, name ->
                    DropdownMenuItem(text = {
                        Text(name, color = if (index == selected) colors.highlight else colors.text)
                    }, onClick = {
                        expanded = false
                        if (index != selected) select(index)
                    })
                }
            }
        }
    }
}

@Composable
private fun PostLimit(label: Int, value: Int, change: (Int) -> Unit) {
    val colors = SaltTheme.colors
    val shape = RoundedCornerShape(12.dp)
    ReviewFieldLine(stringResource(label)) {
        BasicTextField(
            value = if (value == 0) "" else value.toString(),
            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) change(it.toIntOrNull() ?: 0) },
            modifier = Modifier.fillMaxWidth().clip(shape).background(colors.background)
                .border(1.dp, colors.stroke, shape).padding(13.dp),
            textStyle = TextStyle(color = colors.text, fontSize = 15.sp, lineHeight = 22.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            cursorBrush = SolidColor(colors.highlight),
        )
    }
}

@Composable
private fun PostEditor(vm: JourneyShareViewModel) {
    val draft = vm.draft
    val options = draft.options
    val result = draft.result
    val colors = SaltTheme.colors
    var replace by remember { mutableStateOf(false) }
    val valid = options.min in 30..1000 && options.max in options.min..1500
    ReviewCard {
        ShareLabel(R.string.share_post)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                ShareSelect(R.string.share_platform, stringArrayResource(R.array.share_platforms).toList(),
                    platforms.indexOf(options.platform)) {
                    vm.change(draft.copy(options = options.copy(platform = platforms[it])))
                }
            }
            Box(Modifier.weight(1f)) {
                ShareSelect(R.string.share_style, stringArrayResource(R.array.share_styles).toList(),
                    writingStyles.indexOf(options.style)) {
                    vm.change(draft.copy(options = options.copy(style = writingStyles[it])))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                PostLimit(R.string.share_min, options.min) { vm.change(draft.copy(options = options.copy(min = it))) }
            }
            Box(Modifier.weight(1f)) {
                PostLimit(R.string.share_max, options.max) { vm.change(draft.copy(options = options.copy(max = it))) }
            }
        }
        if (!valid) Text(stringResource(R.string.share_limit), color = colors.error, fontSize = 13.sp)
        val label = when {
            vm.generating -> R.string.share_busy
            result == null -> R.string.share_generate
            else -> R.string.share_again
        }
        JourneyButton(stringResource(label), !vm.busy && valid && options.ids.isNotEmpty()) {
            if (result != null && draft.text != result.text) replace = true else vm.generate()
        }
        if (result != null) {
            val message = when {
                result.revision != vm.revision -> R.string.share_old
                draft.blocked(vm.revision) -> R.string.share_blocked
                options != result.options -> R.string.share_stale
                else -> null
            }
            if (message != null) Text(stringResource(message), color = colors.highlight, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareLabel(R.string.share_edit)
                if (result.generated) JourneyBadge(stringResource(R.string.share_ai), colors.subText)
            }
            val shape = RoundedCornerShape(12.dp)
            BasicTextField(
                value = draft.text,
                enabled = !vm.busy,
                onValueChange = {
                    if (it.codePointCount(0, it.length) <= 4000) vm.change(draft.copy(text = it))
                },
                modifier = Modifier.fillMaxWidth().clip(shape).background(colors.background)
                    .border(1.dp, colors.stroke, shape).padding(12.dp),
                textStyle = TextStyle(color = colors.text, fontSize = 15.sp, lineHeight = 25.sp),
                cursorBrush = SolidColor(colors.highlight),
                minLines = 9,
                maxLines = 14,
            )
            val count = draft.text.codePointCount(0, draft.text.length)
            val limits = result.options
            Text(stringResource(R.string.share_count, count, limits.min, limits.max), color = colors.subText, fontSize = 13.sp)
            if (count !in limits.min..limits.max) {
                Text(stringResource(R.string.share_outside), color = colors.highlight, fontSize = 13.sp)
            }
            val claims = draft.claims()
            if (claims.isNotEmpty()) {
                Text(stringResource(R.string.share_claims), color = colors.subText)
                Text(claims.joinToString(" · "), color = colors.error)
                OutlineAction(stringResource(R.string.share_remove_claims), !vm.busy) {
                    vm.change(draft.copy(text = draft.removeClaims()))
                }
            }
        }
    }
    if (replace) YesNoContentDialog(
        title = stringResource(R.string.share_replace_ok),
        confirmText = stringResource(R.string.share_replace_ok),
        onDismissRequest = { replace = false },
        onConfirm = { replace = false; vm.generate() },
    ) { Text(stringResource(R.string.share_replace), color = colors.text) }
}
