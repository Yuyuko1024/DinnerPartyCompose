package cc.dinnerparty.compose.data.journey

import com.google.gson.JsonArray
import com.google.gson.JsonObject

data class JourneySpan(val start: Int, val end: Int, val text: String)

private val clauses = Regex("[^。！？!?；;\\n，,、]+[。！？!?；;，,、]?")
private val punctuation = Regex("[\\s。！？!?；;，,、…—-]*")

private fun JsonObject.spans(source: String): List<JourneySpan> = array("excerpts").mapNotNull {
    val excerpt = it.asJsonObject
    val start = excerpt.int("start")
    val end = excerpt.int("end")
    if (start >= 0 && end in (start + 1)..source.length) JourneySpan(
        start,
        end,
        source.substring(start, end)
    ) else null
}

fun unassignedSpans(doc: JsonObject): List<JourneySpan> {
    val source = doc.objOrNull("source_input")?.str("text").orEmpty()
    val spans = doc.array("stops").flatMap { it.asJsonObject.spans(source) }.sortedBy { it.start }
    val left = mutableListOf<JourneySpan>()
    fun append(start: Int, end: Int) {
        val raw = source.substring(start, end)
        val text = raw.trim()
        val letters = text.filterNot { it in "。！？!?；;，,、" }
        if (letters.codePointCount(0, letters.length) < 4) return
        val offset = start + raw.indexOf(text)
        left.add(JourneySpan(offset, offset + text.length, text))
    }
    clauses.findAll(source).forEach { clause ->
        var cursor = clause.range.first
        val end = clause.range.last + 1
        for (span in spans) {
            if (span.start >= end) break
            if (span.end <= cursor) continue
            if (span.start > cursor) append(cursor, span.start)
            cursor = maxOf(cursor, span.end)
            if (cursor >= end) break
        }
        if (cursor < end) append(cursor, end)
    }
    return left
}

fun JsonObject.addExcerpt(span: JourneySpan, source: String) {
    val merged = mutableListOf<JourneySpan>()
    for (next in (spans(source) + span).sortedBy { it.start }) {
        val last = merged.lastOrNull()
        if (last != null && (next.start <= last.end || punctuation.matches(
                source.substring(
                    last.end,
                    next.start
                )
            ))
        ) {
            val end = maxOf(last.end, next.end)
            merged[merged.lastIndex] =
                JourneySpan(last.start, end, source.substring(last.start, end))
        } else merged.add(next)
    }
    add("excerpts", JsonArray().apply {
        merged.forEach { excerpt ->
            add(JsonObject().apply {
                addProperty("start", excerpt.start)
                addProperty("end", excerpt.end)
                addProperty("text", excerpt.text)
            })
        }
    })
}
