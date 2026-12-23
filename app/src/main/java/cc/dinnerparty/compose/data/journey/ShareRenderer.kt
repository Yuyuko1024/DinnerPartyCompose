package cc.dinnerparty.compose.data.journey

import android.content.Context
import android.graphics.*
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.ShareCover
import cc.dinnerparty.compose.api.model.ShareResult
import cc.dinnerparty.compose.data.repo.JourneyRepo
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.*

internal data class ShareImage(val group: String, val file: File, val warnings: Set<Int>)

internal class ShareRenderer(
    private val context: Context,
    private val repo: JourneyRepo,
    private val entryId: String,
) {
    private val folder = File(context.cacheDir, "diary-preview/${UUID.randomUUID()}")
    private val cache = mutableMapOf<String, File>()
    private val lock = Mutex()

    private suspend fun source(key: String, load: suspend () -> ByteArray): File {
        cache[key]?.takeIf { it.exists() }?.let { return it }
        val bytes = load()
        val file = File.createTempFile("asset", ".bin", folder)
        file.writeBytes(bytes)
        cache[key] = file
        return file
    }

    suspend fun render(result: ShareResult, design: ShareDesign, range: String): List<ShareImage> = lock.withLock {
        folder.mkdirs()
        folder.listFiles()?.filter { it.extension == "png" }?.forEach { it.delete() }
        val cover = result.cover
        val plan = cover.plan(design)
        val assets = mutableMapOf<String, File>()
        for (id in plan.flatMap { it.photos }.distinct()) {
            assets[id] = source("photo:$id") { repo.photo(id) }
        }
        val map = if (design.basemap && plan.any { it.kind == PageKind.Route }) {
            val ids = result.options.ids
            try {
                source("map:${result.revision}:$ids") { repo.coverMap(entryId, result.revision, ids) }
            } catch (error: IOException) {
                android.util.Log.w("JourneyShare", "Map unavailable, drawing route diagram", error)
                null
            }
        } else null
        val sheet = ShareCanvas(context, cover, design, range)
        val images = mutableListOf<ShareImage>()
        try {
            for (page in plan) {
                currentCoroutineContext().ensureActive()
                sheet.draw(page, assets, map) {
                    val output = File.createTempFile("page", ".png", folder)
                    sheet.write(output)
                    images.add(ShareImage(page.key, output, sheet.warnings.toSet()))
                }
            }
            images
        } finally {
            sheet.close()
        }
    }

    fun close() {
        folder.listFiles()?.forEach { it.delete() }
        folder.delete()
    }
}

private data class Palette(val paper: Int, val ink: Int, val accent: Int)

private class ShareCanvas(
    private val context: Context,
    private val cover: ShareCover,
    private val design: ShareDesign,
    private val range: String,
) {
    private val colors = when (design.style) {
        CardStyle.Site -> Palette(0xfff9f8fa.toInt(), 0xff2b2533.toInt(), 0xffec829c.toInt())
        CardStyle.Cream -> Palette(0xfffff8eb.toInt(), 0xff473d31.toInt(), 0xffc36b43.toInt())
        CardStyle.Mint -> Palette(0xffe9f7ef.toInt(), 0xff224f43.toInt(), 0xff32836d.toInt())
        CardStyle.Night -> Palette(0xff182a3b.toInt(), 0xffedf3fa.toInt(), 0xfff3bd66.toInt())
    }
    private val bitmap = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val meta = context.getString(R.string.share_meta, range, cover.stops.size)
    private val caption = cover.captionFor(design)
    private var top = 0f
    private var ink = colors.ink
    val warnings = mutableSetOf<Int>()

    fun write(file: File) = file.outputStream().buffered().use {
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("PNG")
    }

    fun close() = bitmap.recycle()

    private fun start() {
        warnings.clear()
        canvas.drawColor(colors.paper)
        ink = colors.ink
        top = 76f
        paint.color = colors.accent
    }

    private fun layout(text: String, size: Int, bold: Boolean, limit: Int): StaticLayout {
        val pen = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = size.toFloat()
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, pen, 936)
            .setIncludePad(false).setLineSpacing(0f, 1.16f)
        if (limit > 0) builder.setMaxLines(limit).setEllipsize(TextUtils.TruncateAt.END)
        return builder.build()
    }

    private fun printBlock(block: StaticLayout) {
        if (block.getEllipsisCount(block.lineCount - 1) > 0) warnings.add(R.string.share_cut)
        canvas.save()
        canvas.translate(72f, top)
        block.draw(canvas)
        canvas.restore()
        top += block.height + 18
    }

    private fun heading(title: String) {
        canvas.drawRect(72f, 70f, 192f, 82f, paint)
        top = 108f
        printBlock(layout(title, 62, true, 2))
    }

    private fun flow(value: String, bold: Boolean, next: () -> Unit) {
        var remaining = value.trim()
        while (remaining.isNotEmpty()) {
            if (top > 1280) next()
            val block = layout(remaining, if (bold) 40 else 35, bold, 0)
            val bottom = (1368 - top).toInt()
            var lines = block.lineCount
            while (lines > 0 && block.getLineBottom(lines - 1) > bottom) lines--
            if (lines == 0) {
                next()
                continue
            }
            val end = block.getLineEnd(lines - 1)
            canvas.save()
            canvas.translate(72f, top)
            canvas.clipRect(0, 0, 936, block.getLineBottom(lines - 1))
            block.draw(canvas)
            canvas.restore()
            top += block.getLineBottom(lines - 1) + 22
            remaining = remaining.substring(end)
            if (remaining.isNotEmpty()) next()
        }
    }

    private fun photo(file: File, box: RectF, focus: Int = 50, radius: Float = 0f) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, opts)
        val target = max(box.width(), box.height()) * 1.5f
        while (max(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > target * 2) {
            opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
        }
        opts.inJustDecodeBounds = false
        val image = BitmapFactory.decodeFile(file.path, opts) ?: throw IOException("Image decode")
        try {
            val scale = max(box.width() / image.width, box.height() / image.height)
            val width = image.width * scale
            val height = image.height * scale
            val left = box.left - (width - box.width()) * focus / 100
            val upper = box.top - (height - box.height()) * focus / 100
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
            canvas.drawBitmap(image, null, RectF(left, upper, left + width, upper + height), paint)
            canvas.restore()
        } finally {
            image.recycle()
        }
    }

    private fun drawCover(page: SharePage, assets: Map<String, File>) {
        val id = page.photos.first()
        photo(assets.getValue(id), RectF(0f, 0f, 1080f, 1440f), design.focus[id] ?: 50)
        ink = Color.WHITE
        val blocks = buildList {
            add(layout(page.stop?.name ?: cover.title, 72, true, 2))
            val line = page.stop?.let { listOf(range, it.at.drop(11)).filter(String::isNotBlank).joinToString(" · ") }
            add(layout(line ?: meta, 31, false, 1))
            if (caption.isNotBlank()) add(layout(caption, 38, false, 3))
        }
        top = 1360f - blocks.sumOf { it.height + 18 }
        paint.shader = LinearGradient(0f, top - 240, 0f, 1440f, Color.TRANSPARENT, 0xd9000000.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 1080f, 1440f, paint)
        paint.shader = null
        blocks.forEach(::printBlock)
    }

    private fun drawCollage(page: SharePage, assets: Map<String, File>) {
        val count = page.photos.size
        val cols = if (count == 1) 1 else if (count <= 4) 2 else 3
        val rows = (count + cols - 1) / cols
        val width = 1088f / cols
        val height = 1098f / rows
        page.photos.forEachIndexed { index, id ->
            val left = index % cols * width
            val upper = index / cols * height
            photo(assets.getValue(id), RectF(left, upper, left + width - 8, upper + height - 8), design.focus[id] ?: 50)
        }
        top = 1140f
        printBlock(layout(cover.title, 60, true, 1))
        printBlock(layout(caption.ifBlank { range }, 34, false, 2))
    }

    private fun drawStop(page: SharePage, assets: Map<String, File>, next: () -> Unit) {
        val stop = requireNotNull(page.stop)
        page.photos.firstOrNull()?.let { id ->
            photo(assets.getValue(id), RectF(0f, 0f, 1080f, 860f), design.focus[id] ?: 50)
            page.photos.drop(1).forEachIndexed { index, thumb ->
                val left = 848f - index * 174
                val box = RectF(left, 664f, left + 160, 824f)
                paint.color = Color.WHITE
                canvas.drawRoundRect(RectF(box).apply { inset(-5f, -5f) }, 21f, 21f, paint)
                photo(assets.getValue(thumb), box, radius = 18f)
            }
            top = 860f
        }
        marker(108f, if (page.photos.isEmpty()) 110f else top, page.index + 1)
        top += 78
        printBlock(layout(stop.name, 56, true, 2))
        if (stop.at.isNotBlank()) printBlock(layout(stop.at.replace('T', ' '), 30, false, 1))
        flow(stop.text, false, next)
    }

    private fun marker(left: Float, upper: Float, number: Int) {
        paint.color = colors.accent
        canvas.drawCircle(left, upper, 30f, paint)
        paint.color = if (Color.luminance(colors.accent) > 0.38f) Color.BLACK else Color.WHITE
        paint.textSize = 28f
        paint.typeface = Typeface.DEFAULT_BOLD
        val label = number.toString()
        canvas.drawText(label, left - paint.measureText(label) / 2, upper + 10, paint)
    }

    private fun diagram() {
        val stops = cover.stops.withIndex().filter { it.value.located }
        val ratio = cos(Math.toRadians(stops.map { it.value.lat!! }.average()))
        val east = stops.map { it.value.lng!! * ratio }
        val north = stops.map { it.value.lat!! }
        val span = maxOf(east.max() - east.min(), north.max() - north.min(), 0.001)
        val points = stops.indices.map { index ->
            PointF(540f + ((east[index] - (east.max() + east.min()) / 2) * 740 / span).toFloat(),
                560f - ((north[index] - (north.max() + north.min()) / 2) * 470 / span).toFloat())
        }
        paint.color = colors.accent
        paint.strokeWidth = 7f
        paint.pathEffect = DashPathEffect(floatArrayOf(15f, 10f), 0f)
        points.zipWithNext().forEach { (from, to) -> canvas.drawLine(from.x, from.y, to.x, to.y, paint) }
        paint.pathEffect = null
        val used = mutableListOf<PointF>()
        points.forEachIndexed { index, point ->
            var target = point
            var step = 0
            while (used.any { hypot(it.x - target.x, it.y - target.y) < 64 } && step < 120) {
                step++
                val angle = step * 2.4
                val radius = sqrt(step.toDouble()) * 43
                target = PointF((point.x + cos(angle) * radius).toFloat().coerceIn(96f, 984f),
                    (point.y + sin(angle) * radius).toFloat().coerceIn(268f, 830f))
            }
            used.add(target)
            paint.color = colors.accent
            paint.strokeWidth = 3f
            canvas.drawLine(point.x, point.y, target.x, target.y, paint)
            marker(target.x, target.y, stops[index].index + 1)
        }
    }

    private fun drawRoute(map: File?, next: () -> Unit) {
        heading(cover.title)
        top = maxOf(top, 240f)
        val box = RectF(60f, top, 1020f, top + 640)
        if (map != null) photo(map, box, radius = 28f)
        else {
            if (design.basemap) warnings.add(R.string.share_map_fallback)
            paint.color = 0x147f7f7f
            canvas.drawRoundRect(box, 28f, 28f, paint)
            diagram()
        }
        top = box.bottom + 18
        if (map == null) printBlock(layout(context.getString(R.string.share_diagram), 25, false, 1))
        cover.stops.forEachIndexed { index, stop -> flow("${index + 1}. ${stop.name}", false, next) }
    }

    fun draw(page: SharePage, assets: Map<String, File>, map: File?, emit: () -> Unit) {
        start()
        val next = {
            emit()
            start()
            heading(context.getString(R.string.share_continued, page.stop?.name ?: cover.title))
        }
        when (page.kind) {
            PageKind.Cover -> drawCover(page, assets)
            PageKind.Collage -> drawCollage(page, assets)
            PageKind.Route -> drawRoute(map, next)
            PageKind.Stop -> drawStop(page, assets, next)
            PageKind.Text -> {
                heading(cover.title)
                printBlock(layout(meta, 30, false, 2))
                if (caption.isNotBlank()) printBlock(layout(caption, 38, false, 3))
                cover.stops.forEachIndexed { index, stop ->
                    val time = stop.at.replace('T', ' ').takeIf { it.isNotBlank() }
                    val name = listOfNotNull("${index + 1}. ${stop.name}", time).joinToString(" · ")
                    flow(name, true, next)
                    flow(stop.text, false, next)
                }
            }
        }
        emit()
    }
}
