package cc.dinnerparty.compose.data.journey

import cc.dinnerparty.compose.api.model.*
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class SharePlanTest {
    private val cafe = ShareStop("a", "小店", "不错。还会来。", "", listOf("1", "2"), 31.0, 120.0)
    private val park = ShareStop("b", "公园", "", "", listOf("3"))
    private val cover = ShareCover("旅途", "2026-12-19", "2026-12-19", "两站", listOf(cafe, park))
    private val options = ShareOptions(listOf("a", "b"), notes = true, expenses = true)
    private val post = ShareResult(5, "好吃。排队十分钟！还会来。", true, listOf(ShareClaim("十分钟")), options, cover)
    private val draft = ShareDraft(options, post, post.text)

    @Test fun onlyConfirmedVisitedStopsCanBeSelected() {
        val doc = JsonParser.parseString("""{"stops":[
            {"id":"a","name":"小店","confirmed":true,"visit_status":"visited"},
            {"id":"b","name":"公园","confirmed":false,"visit_status":"visited"},
            {"id":"c","name":"学校","confirmed":true,"visit_status":"planned"}]}""").asJsonObject
        assertEquals(mapOf("a" to "小店"), JourneyEntry("id", 5, doc, "private", null).visitedStops())
    }

    @Test fun restoredScopeNeverSelectsNewStops() {
        val restored = draft.restrictTo(setOf("b", "new"))
        assertEquals(listOf("b"), restored.options.ids)
        assertTrue(restored.blocked(5))
        assertTrue(draft.restrictTo(setOf("new")).options.ids.isEmpty())
    }

    @Test fun narrowedOrSupersededDraftCannotBeExported() {
        assertTrue(draft.blocked(6))
        assertTrue(draft.copy(options = options.copy(ids = listOf("b"))).blocked(5))
        assertTrue(draft.copy(options = options.copy(notes = false)).blocked(5))
        assertTrue(draft.copy(options = options.copy(expenses = false)).blocked(5))
        assertFalse(draft.copy(options = options.copy(style = "简洁")).blocked(5))
        assertFalse(draft.copy(options = options.copy(ids = listOf("b", "a", "c"))).blocked(5))
    }

    @Test fun variantsSelectOnlyCoverPhotosAndFallBackToText() {
        val single = cover.copy(stops = listOf(cafe))
        assertEquals(ShareTemplate.Single, single.resolve(ShareTemplate.Auto))
        assertEquals("不错。", single.captionFor(ShareDesign()))
        val noPhoto = single.copy(stops = listOf(cafe.copy(photos = emptyList())))
        ShareTemplate.entries.forEach { assertEquals(ShareTemplate.Text, noPhoto.resolve(it)) }
        val collage = cover.copy(stops = listOf(park, park.copy(id = "c", photos = listOf("4"))))
        assertEquals(ShareTemplate.Collage, collage.resolve(ShareTemplate.Auto))
        assertEquals(listOf("4", "3"), collage.plan(ShareDesign(coverPhoto = "4")).single().photos)
        assertEquals(listOf("1"), single.plan(ShareDesign(coverPhoto = "unselected")).single().photos)
    }

    @Test fun multiPageOrderMainPhotoAndRemovalSurviveLocalRestore() {
        val design = ShareDesign(order = listOf("stop:a", "cover"), removed = setOf("stop:b"),
            mainPhotos = mapOf("a" to "2"), focus = mapOf("2" to 80))
        val edited = draft.copy(text = "手动修改", design = design)
        val gson = Gson()
        assertEquals(edited, gson.fromJson(gson.toJson(edited), ShareDraft::class.java))
        val pages = cover.plan(design)
        assertEquals(listOf("stop:a", "cover", "route"), pages.map { it.key })
        assertEquals(listOf("2", "1"), pages.first().photos)
        assertEquals(2, cover.plan(design.copy(route = false)).size)
        assertEquals(4, cover.plan(design.reset()).size)
    }

    @Test fun claimRemovalKeepsOtherSentencesAndExportLabel() {
        assertEquals("好吃。还会来。", draft.removeClaims())
        val changed = draft.copy(text = draft.removeClaims())
        assertTrue(changed.claims().isEmpty())
        assertEquals("好吃。还会来。\n\nAI", changed.exportText("AI"))
        assertEquals(post.text, draft.copy(result = post.copy(generated = false)).exportText("AI"))
    }
}
