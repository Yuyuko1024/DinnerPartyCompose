package cc.dinnerparty.compose.data.journey

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyDocumentTest {
    @Test
    fun duplicatePhrasesKeepSeparateOffsets() {
        val source = "午餐点了牛肉，午餐点了牛肉。"
        val stop = JourneyDoc.newStop()
        val doc = JsonObject().apply {
            add("source_input", JsonObject().apply { addProperty("text", source) })
            add("stops", JsonArray().apply { add(stop) })
        }
        val spans = unassignedSpans(doc)
        assertEquals(2, spans.size)
        stop.addExcerpt(spans.last(), source)
        assertEquals(listOf(spans.first()), unassignedSpans(doc))
        stop.addExcerpt(spans.first(), source)
        assertEquals(1, stop.array("excerpts").size())
        assertEquals(source, stop.originalText())
        assertEquals(emptyList<JourneySpan>(), unassignedSpans(doc))
    }

    @Test
    fun movingMiddleStopPreservesBothNeighbours() {
        val doc = JsonObject().apply {
            add("stops", JsonArray().apply {
                for (id in listOf("first", "middle", "last")) add(JsonObject().apply { addProperty("id", id) })
            })
        }
        fun ids() = doc.array("stops").map { it.asJsonObject.str("id") }
        doc.moveJourneyStop("middle", 1)
        assertEquals(listOf("first", "last", "middle"), ids())
        doc.moveJourneyStop("middle", 1)
        doc.moveJourneyStop("missing", -1)
        assertEquals(listOf("first", "last", "middle"), ids())
        doc.moveJourneyStop("middle", -1)
        assertEquals(listOf("first", "middle", "last"), ids())
    }
}
