package cc.dinnerparty.compose.data.journey

import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.ShareCover
import cc.dinnerparty.compose.api.model.ShareOptions
import cc.dinnerparty.compose.api.model.ShareResult
import cc.dinnerparty.compose.api.model.ShareStop

internal val platforms = listOf("小红书", "朋友圈", "手账", "日记")
internal val writingStyles = listOf("自然", "活泼", "简洁", "文艺")

internal fun JourneyEntry.visitedStops() = document.array("stops").map { it.asJsonObject }
    .filter { it.flag("confirmed") && it.str("visit_status") == "visited" }
    .associate { it.str("id") to it.str("name") }

internal enum class ShareTemplate { Auto, Single, Multi, Collage, Text }
internal enum class CardStyle { Site, Cream, Mint, Night }
internal enum class PageKind { Cover, Stop, Route, Collage, Text }

internal data class ShareDesign(
    val template: ShareTemplate = ShareTemplate.Auto,
    val style: CardStyle = CardStyle.Site,
    val caption: String? = null,
    val coverPhoto: String? = null,
    val mainPhotos: Map<String, String> = emptyMap(),
    val focus: Map<String, Int> = emptyMap(),
    val route: Boolean = true,
    val basemap: Boolean = false,
    val order: List<String> = emptyList(),
    val removed: Set<String> = emptySet(),
) {
    fun reset(next: ShareTemplate = template) =
        copy(template = next, caption = null, order = emptyList(), removed = emptySet())
}

internal data class ShareDraft(
    val options: ShareOptions,
    val result: ShareResult? = null,
    val text: String = "",
    val design: ShareDesign = ShareDesign(),
) {
    fun restrictTo(visited: Set<String>): ShareDraft {
        val kept = visited.filter { it in options.ids }
        return copy(options = options.copy(ids = kept))
    }

    fun blocked(revision: Int): Boolean {
        val source = result ?: return true
        val previous = source.options
        return revision != source.revision || !options.ids.containsAll(previous.ids) ||
            previous.notes && !options.notes || previous.expenses && !options.expenses
    }

    fun exportText(label: String) = if (result?.generated == true) "$text\n\n$label" else text

    fun claims() = result?.unsupported.orEmpty().map { it.text }.filter { it.isNotBlank() && it in text }.distinct()

    fun removeClaims(): String {
        val claims = claims()
        return text.split(Regex("(?<=[。！？!?\n])")).filterNot { line -> claims.any { it in line } }
            .joinToString("").trim()
    }
}

internal data class SharePage(
    val key: String,
    val kind: PageKind,
    val photos: List<String> = emptyList(),
    val stop: ShareStop? = null,
    val index: Int = 0,
)

internal fun ShareCover.photos() = stops.flatMap { it.photos }.distinct()

internal fun ShareCover.resolve(template: ShareTemplate): ShareTemplate = when {
    stops.none { it.photos.isNotEmpty() } -> ShareTemplate.Text
    template != ShareTemplate.Auto -> template
    stops.size == 1 -> ShareTemplate.Single
    stops.any { it.located } -> ShareTemplate.Multi
    else -> ShareTemplate.Collage
}

internal fun ShareCover.captionFor(design: ShareDesign): String {
    design.caption?.let { return it }
    if (resolve(design.template) != ShareTemplate.Single) return caption
    val first = stops.first().text.trim().split(Regex("(?<=[。！？!?\n])"), limit = 2).first()
    return first.take(first.offsetByCodePoints(0, minOf(first.codePointCount(0, first.length), 60))).trim()
}

private fun List<String>.prioritize(id: String?) =
    if (id != null && id in this) listOf(id) + (this - id) else this

internal fun ShareCover.plan(design: ShareDesign): List<SharePage> {
    val photos = photos().prioritize(design.coverPhoto)
    val pages = when (resolve(design.template)) {
        ShareTemplate.Single -> listOf(SharePage("cover", PageKind.Cover, photos.take(1), stops.first()))
        ShareTemplate.Multi -> buildList {
            add(SharePage("cover", PageKind.Cover, photos.take(1)))
            stops.forEachIndexed { index, stop ->
                val selected = stop.photos.prioritize(design.mainPhotos[stop.id])
                add(SharePage("stop:${stop.id}", PageKind.Stop, selected.take(4), stop, index))
            }
            if (design.route && stops.any { it.located }) add(SharePage("route", PageKind.Route))
        }
        ShareTemplate.Collage -> listOf(SharePage("collage", PageKind.Collage, photos.take(9)))
        else -> listOf(SharePage("text", PageKind.Text))
    }
    val visible = pages.filterNot { it.key in design.removed }.ifEmpty { pages.take(1) }
    return visible.sortedBy { design.order.indexOf(it.key).takeIf { rank -> rank >= 0 } ?: Int.MAX_VALUE }
}
