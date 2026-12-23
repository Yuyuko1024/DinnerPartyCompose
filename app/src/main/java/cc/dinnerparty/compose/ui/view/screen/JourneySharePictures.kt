package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.ShareCover
import cc.dinnerparty.compose.data.journey.*
import cc.dinnerparty.compose.ui.viewmodel.JourneyShareViewModel
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.SaltTheme
import kotlin.math.roundToInt

@Composable
private fun SharePage.label() = when (kind) {
    PageKind.Cover -> stringResource(R.string.share_cover)
    PageKind.Collage -> stringResource(R.string.share_collage)
    PageKind.Route -> stringResource(R.string.share_overview)
    PageKind.Text -> stringResource(R.string.share_text_card)
    PageKind.Stop -> "${index + 1} · ${stop?.name}"
}

@Composable
internal fun SharePictures(vm: JourneyShareViewModel, cover: ShareCover) {
    val draft = vm.draft
    val design = draft.design
    val template = cover.resolve(design.template)
    val templates = stringArrayResource(R.array.share_templates).toMutableList()
    templates[0] = stringResource(R.string.share_auto, templates[cover.resolve(ShareTemplate.Auto).ordinal])
    val plan = cover.plan(design)
    val full = cover.plan(design.copy(removed = emptySet()))
    val colors = SaltTheme.colors
    var viewer by remember { mutableIntStateOf(-1) }
    fun update(next: ShareDesign) = vm.change(draft.copy(design = next))
    ReviewCard {
        ShareLabel(R.string.share_images)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) {
                ShareSelect(R.string.share_template, templates, design.template.ordinal) {
                    update(design.reset(ShareTemplate.entries[it]))
                }
            }
            Box(Modifier.weight(1f)) {
                ShareSelect(R.string.share_palette, stringArrayResource(R.array.share_palettes).toList(), design.style.ordinal) {
                    update(design.copy(style = CardStyle.entries[it]))
                }
            }
        }
        if (template != design.template && design.template != ShareTemplate.Auto) {
            Text(stringResource(R.string.share_fallback), color = colors.subText)
        }
        ShareLabel(if (template == ShareTemplate.Single) R.string.share_phrase else R.string.share_caption)
        ReviewTextField(cover.captionFor(design), "", { update(design.copy(caption = it.take(100))) }, true)
        if (template != ShareTemplate.Text) {
            ShareLabel(R.string.share_cover_photo)
            val selected = full.firstOrNull { it.kind == PageKind.Cover || it.kind == PageKind.Collage }?.photos?.firstOrNull()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cover.photos().forEachIndexed { index, id ->
                    val shape = RoundedCornerShape(10.dp)
                    Box(Modifier.size(76.dp).clip(shape).clickable { update(design.copy(coverPhoto = id)) }) {
                        AsyncImage(journeyImage(id), stringResource(R.string.share_photo, index + 1),
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (id == selected) {
                            Box(Modifier.fillMaxSize().border(3.dp, colors.highlight, shape))
                            Text("✓", Modifier.align(Alignment.TopEnd).background(colors.highlight, CircleShape)
                                .padding(horizontal = 5.dp), color = colors.onHighlight)
                        }
                    }
                }
            }
        }
        if (template == ShareTemplate.Multi && cover.stops.any { it.located }) {
            ShareCheck(stringResource(R.string.share_route), design.route, !vm.busy) {
                update(design.copy(route = it, removed = design.removed - "route"))
            }
        }
        if (plan.any { it.kind == PageKind.Route }) {
            ShareCheck(stringResource(R.string.share_basemap), design.basemap && vm.mapAllowed, vm.mapAllowed && !vm.busy) {
                update(design.copy(basemap = it))
            }
            if (!vm.mapAllowed) Text(stringResource(R.string.share_no_map), color = colors.subText, fontSize = 13.sp)
        }
        val error = vm.renderError
        when {
            vm.rendering -> Text(stringResource(R.string.share_render), color = colors.subText)
            error != null -> {
                Text(error, color = colors.error)
                OutlineAction(stringResource(R.string.journey_reload)) { vm.redraw() }
            }
            else -> Text(stringResource(R.string.share_pages, vm.images.size), color = colors.subText, fontSize = 14.sp)
        }
        plan.forEach { page ->
            key(page.key) { PageSettings(vm, page, plan) { viewer = it } }
        }
        full.filterNot { it in plan }.forEach { page ->
            JourneyTextAction(stringResource(R.string.share_restore, page.label())) {
                update(design.copy(removed = design.removed - page.key))
            }
        }
    }
    if (viewer in vm.images.indices) SharePreview(vm.images, viewer, null) { viewer = -1 }
}

@Composable
private fun PageSettings(vm: JourneyShareViewModel, page: SharePage, plan: List<SharePage>, preview: (Int) -> Unit) {
    val draft = vm.draft
    val design = draft.design
    val index = plan.indexOf(page)
    val images = vm.images.filter { it.group == page.key }
    val colors = SaltTheme.colors
    val label = page.label()
    fun update(next: ShareDesign) = vm.change(draft.copy(design = next))
    fun move(delta: Int) {
        val keys = plan.map { it.key }.toMutableList()
        keys.add(index + delta, keys.removeAt(index))
        update(design.copy(order = keys))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val shape = RoundedCornerShape(10.dp)
        Column(Modifier.width(90.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val thumb = Modifier.fillMaxWidth().aspectRatio(0.75f).clip(shape)
                .background(colors.background).border(1.dp, colors.stroke, shape)
            if (images.isEmpty()) Box(thumb)
            images.forEach { image ->
                AsyncImage(image.file, label, thumb.clickable { preview(vm.images.indexOf(image)) })
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${index + 1}. $label", color = colors.text, fontSize = 15.sp)
            images.flatMap { it.warnings }.distinct().forEach {
                Text(stringResource(it), fontSize = 13.sp, color = colors.error)
            }
            val stop = page.stop
            if (page.kind == PageKind.Stop && stop != null && stop.photos.size > 1) {
                val choices = stop.photos.indices.map { stringResource(R.string.share_photo, it + 1) }
                ShareSelect(R.string.share_main, choices, stop.photos.indexOf(page.photos.first())) {
                    update(design.copy(mainPhotos = design.mainPhotos + (stop.id to stop.photos[it])))
                }
            }
            page.photos.firstOrNull()?.let { id ->
                ShareLabel(R.string.share_focus)
                Slider(
                    value = (design.focus[id] ?: 50).toFloat(),
                    onValueChange = { update(design.copy(focus = design.focus + (id to it.roundToInt()))) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.highlight, activeTrackColor = colors.highlight),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(-1, 1).forEach { delta ->
                    val enabled = !vm.busy && index + delta in plan.indices
                    IconButton(onClick = { move(delta) }, enabled = enabled,
                        modifier = Modifier.size(48.dp).border(1.dp, colors.stroke, CircleShape)) {
                        Icon(if (delta < 0) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                            stringResource(if (delta < 0) R.string.share_up else R.string.share_down),
                            Modifier.size(18.dp), tint = if (enabled) colors.text else colors.subText.copy(alpha = 0.55f))
                    }
                }
                val enabled = plan.size > 1 && !vm.busy
                val tone = colors.error.copy(alpha = if (enabled) 1f else 0.45f)
                Box(Modifier.heightIn(min = 48.dp).border(1.dp, tone.copy(alpha = 0.38f), CircleShape)
                    .clip(CircleShape).clickable(enabled, role = Role.Button) {
                        update(design.copy(removed = design.removed + page.key))
                    }.padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.share_remove), color = tone, fontSize = 13.sp)
                }
            }
        }
    }
}
