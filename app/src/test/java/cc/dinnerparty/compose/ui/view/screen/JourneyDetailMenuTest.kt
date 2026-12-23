package cc.dinnerparty.compose.ui.view.screen

import cc.dinnerparty.compose.api.model.JourneyEntry
import cc.dinnerparty.compose.api.model.JourneyPublicationState
import cc.dinnerparty.compose.data.journey.JourneyDoc
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JourneyDetailMenuTest {
    private val entry = JourneyEntry(
        id = "private-id",
        revision = 5,
        document = JsonObject(),
        visibility = JourneyDoc.Public,
        publication = JourneyPublicationState(publicId = "public-7", version = 3),
    )

    @Test
    fun publicMenuMatchesWebOrder() {
        assertEquals(
            listOf(DetailAction.History, DetailAction.Copy, DetailAction.Link, DetailAction.Withdraw, DetailAction.Delete),
            entry.menuActions(),
        )
        assertEquals("https://www.dinnerparty.cc/?diary=public-7", entry.publicLink())
    }

    @Test
    fun withdrawnDiaryCannotCopyAnOldLink() {
        val withdrawn = entry.copy(visibility = JourneyDoc.Private, publication = entry.publication?.copy(status = "withdrawn"))
        assertEquals(
            listOf(DetailAction.History, DetailAction.Copy, DetailAction.Publish, DetailAction.Delete),
            withdrawn.menuActions(),
        )
        assertNull(withdrawn.publicLink())
    }

    @Test
    fun linkNeverFallsBackToPersonalEntryId() {
        assertNull(entry.copy(publication = null).publicLink())
        assertNull(entry.copy(publication = JourneyPublicationState(publicId = " ")).publicLink())
        val encoded = entry.copy(publication = JourneyPublicationState(publicId = "day&night"))
        assertEquals("https://www.dinnerparty.cc/?diary=day%26night", encoded.publicLink())
    }
}
