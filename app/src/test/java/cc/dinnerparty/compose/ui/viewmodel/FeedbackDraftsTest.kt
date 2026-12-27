package cc.dinnerparty.compose.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FeedbackDraftsTest {
    private val drafts = FeedbackDrafts()
    private val empty = FeedbackUiState()

    @Test
    fun menuAndReportKeepSeparateDrafts() {
        val report = drafts.open("alice", "地点 42\n", empty)
        assertEquals(FeedbackTypes.Report, report.type)
        assertFalse(report.canSubmit)
        val edited = report.copy(content = "地点 42\n已停业")
        val menu = drafts.open("alice", "", edited)
        assertEquals(empty, menu)
        val suggestion = menu.copy(type = FeedbackTypes.Suggestion, content = "改进搜索")
        assertEquals(edited, drafts.open("alice", "地点 42\n", suggestion))
        assertEquals(suggestion, drafts.open("alice", "", edited))
    }

    @Test
    fun changingPlaceOrAccountDropsUnrelatedContent() {
        val menu = drafts.open("alice", "", empty).copy(content = "个人意见")
        val report = drafts.open("alice", "地点 42", menu).copy(content = "已停业")
        val next = drafts.open("alice", "地点 43", report)
        assertEquals("地点 43", next.content)
        assertEquals(empty, drafts.open("bob", "", next))
        assertEquals("地点 42", drafts.open("bob", "地点 42", empty).content)
    }

    @Test
    fun submittingOneDraftLeavesTheOtherIntact() {
        val menu = drafts.open("alice", "", empty).copy(content = "搜索建议")
        drafts.open("alice", "地点 42", menu)
        assertEquals(menu, drafts.open("alice", "", empty.copy(submitted = true)))
        assertEquals("地点 42", drafts.open("alice", "地点 42", menu).content)
    }
}
