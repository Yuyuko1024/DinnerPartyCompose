package cc.dinnerparty.compose.data.journey

import cc.dinnerparty.compose.api.apis.JourneyApi
import cc.dinnerparty.compose.api.apis.PlaceApi
import cc.dinnerparty.compose.api.model.ComposeDeleteBody
import cc.dinnerparty.compose.api.model.DraftDeleteBody
import cc.dinnerparty.compose.api.model.EntryDeleteBody
import cc.dinnerparty.compose.api.model.JourneyGenerateBody
import cc.dinnerparty.compose.api.model.ShareOptions
import cc.dinnerparty.compose.data.repo.JourneyRepo
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class JourneyApiTest {
    private val requests = mutableListOf<Request>()
    private val replies = ArrayDeque<String>()
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        requests.add(request)
        val reply = replies.removeFirst()
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .message("OK")
            .code(if (reply.isEmpty()) 204 else 200)
            .body(reply.toResponseBody())
            .build()
    }.build()
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://example.invalid/backend/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    private val api = retrofit.create(JourneyApi::class.java)

    @Test
    fun placeCardOpensPublicSnapshotAtMatchingStop() = runBlocking {
        replies.addLast("""{
            "total":1,"items":[{"public_id":"public-7","title":"晚饭",
                "stops":[{"stop_id":"second","excerpt":[],"media_ids":["photo"]}]}]
        }""")
        replies.addLast("""{
            "public_id":"public-7","title":"晚饭","author":{"username":"作者"},
            "start_date":"2026-12-18","end_date":"2026-12-18","ai_assisted":true,
            "summary":"一天","text":"日记正文","entry_media_ids":["cover"],
            "stops":[
                {"id":"first","index":0,"name":"早餐","place_id":null,"media_ids":[],"excerpt":[]},
                {"id":"second","index":2,"name":"晚餐","place_id":42,"media_ids":["photo"],
                 "excerpt":[{"kind":"quote","text":"这里的牛肉面很好吃"}]}
            ]
        }""")
        val card = retrofit.create(PlaceApi::class.java).getPlaceDiaries(42, 3, null).items.single()
        val snapshot = JourneyRepo(api).publicJourney(card.publicId)
        assertEquals("/backend/places/42/diaries", requests.first().url.encodedPath)
        assertEquals("/backend/api/public/journeys/public-7", requests.last().url.encodedPath)
        assertEquals("作者", snapshot.author?.username)
        assertEquals(listOf("cover"), snapshot.entryMediaIds)
        assertEquals(true, snapshot.aiAssisted)
        val stop = snapshot.stops.single { it.id == card.stops.first().stopId }
        assertEquals(42L, stop.placeId)
        assertEquals("这里的牛肉面很好吃", stop.excerpt.single().text)
        assertEquals(listOf("photo"), stop.mediaIds)
        assertEquals(null, snapshot.stops.first().placeId)
    }

    @Test
    fun shareSendsOnlyScopeAndRevisionAndFetchesPrivateAssets() = runBlocking {
        replies.addLast("""{
          "text":"一碗面","generated":true,"revision":12,"unsupported":[{"text":"排队5分钟"}],
          "options":{"platform":"小红书","style":"自然","min":100,"max":500,
                     "include_notes":false,"include_expenses":false,"stop_ids":["shop"]},
          "cover":{"title":"我的一天","start_date":"2026-12-23","end_date":"2026-12-23","caption":"一站",
                   "stops":[{"id":"shop","name":"面馆","at":"","text":"","media_ids":["photo"],"lat":31,"lng":120}]}
        }""")
        replies.addLast("map")
        replies.addLast("photo")
        val repo = JourneyRepo(api)
        val options = ShareOptions(ids = listOf("shop"))
        val post = repo.share("mine", options.copy(revision = 12))
        assertEquals("POST", requests.first().method)
        checkRequest(0, "mine/share", """{"base_revision":12,"stop_ids":["shop"],"include_notes":false,
            "include_expenses":false,"platform":"小红书","style":"自然","min":100,"max":500}""")
        assertEquals(options, post.options)
        assertEquals("排队5分钟", post.unsupported.single().text)
        assertEquals(listOf("photo"), post.cover.photos())
        assertEquals("map", repo.coverMap("mine", 12, options.ids).decodeToString())
        checkRequest(1, "mine/cover-map", """{"base_revision":12,"stop_ids":["shop"]}""")
        assertEquals("photo", repo.photo("photo").decodeToString())
        assertEquals("/backend/api/journeys/media/photo", requests.last().url.encodedPath)
    }

    @Test
    fun calendarAndSearchReadCardMetadata() = runBlocking {
        val rows = """[{"id":"mine","title":"我的一天","start_date":"2026-12-19","end_date":"2026-12-19",
            "stop_count":4,"places":["待选店","面馆","茶馆"],"visibility":"public","cover_media_id":"cover"},
            {"id":"second","title":"回家","stop_count":0,"places":[],"visibility":"private"}]"""
        replies.addLast("""{"entries":$rows,"draft_dates":[],"unfinished_count":0}""")
        replies.addLast(rows)
        val repo = JourneyRepo(api)
        val entries = repo.month(java.time.YearMonth.of(2026, 12)).entries
        assertEquals(entries, repo.search("回", ""))
        assertEquals(4, entries.first().stopCount)
        assertEquals(listOf("待选店", "面馆", "茶馆"), entries.first().places)
        assertEquals("cover", entries.first().coverMediaId)
        assertEquals("public", entries.first().visibility)
        assertEquals("private", entries.last().visibility)
        assertEquals(null, entries.last().coverMediaId)
    }

    @Test
    fun editingResumesOnlyDraftsOfTheCurrentRevision() = runBlocking {
        replies.addLast("""{"id":"mine","revision":9,"document":{},"visibility":"private"}""")
        replies.addLast("""{"review":[],"material":[],"generating":[],"editing":[
            {"id":"old","journey_id":"mine","base_revision":8,"title":"旧草稿"},
            {"id":"other","journey_id":"other","base_revision":9,"title":"另一篇"}
        ]}""")
        replies.addLast("""{"review":[],"material":[],"generating":[],"editing":[
            {"id":"current","journey_id":"mine","base_revision":9,"title":"当日草稿"}
        ]}""")
        val repo = JourneyRepo(api)
        val entry = repo.entry("mine")
        assertEquals(null, repo.pendingEdit(entry))
        assertEquals("current", repo.pendingEdit(entry)?.id)
    }

    @Test
    fun detailUsesPublicationVersionAndEntryRevisionSeparately() = runBlocking {
        replies.addLast("""{
            "id":"mine","revision":8,"document":{"title":"我的一天"},"visibility":"public",
            "publication":{"version":3,"public_id":"pub","linked_places":2,"outdated":true}
        }""")
        replies.addLast("""[{"revision":8,"created_at":"2026-12-18T10:20:00Z"},{"revision":5,"created_at":"2026-12-17T10:20:00Z"}]""")
        replies.addLast("""{"id":"mine","revision":9,"document":{"title":"旧标题"}}""")
        replies.addLast("""{"status":"withdrawn","version":4,"public_id":"pub"}""")
        val repo = JourneyRepo(api)
        val entry = repo.entry("mine")
        val publication = requireNotNull(entry.publication)
        assertEquals(2, publication.linkedPlaces)
        assertEquals(true, publication.outdated)
        val history = repo.revisions(entry.id)
        assertEquals("/backend/api/journeys/mine/revisions", requests[1].url.encodedPath)
        val restored = repo.restore(entry.id, history.last().revision, entry.revision)
        assertEquals(9, restored.revision)
        assertEquals("旧标题", restored.document.str("title"))
        checkRequest(2, "mine/restore", """{"revision":5,"base_revision":8}""")
        assertEquals("withdrawn", repo.withdraw(entry.id, requireNotNull(publication.version)).status)
        checkRequest(3, "mine/publication", """{"version":3}""")
        assertEquals(listOf("GET", "GET", "POST", "DELETE"), requests.map { it.method })
    }

    @Test
    fun copySendsDocumentWithoutPublicationOrId() = runBlocking {
        replies.addLast("""{"id":"new-id","revision":1,"document":{"title":"午餐"}}""")
        val doc = JsonParser.parseString("""{"title":"午餐"}""").asJsonObject
        val copy = JourneyRepo(api).copyEntry(doc)
        assertEquals("new-id", copy.id)
        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/backend/api/journeys", request.url.encodedPath)
        val body = Buffer()
        requireNotNull(request.body).writeTo(body)
        assertEquals(JsonParser.parseString("""{"document":{"title":"午餐"}}"""), JsonParser.parseString(body.readUtf8()))
    }

    @Test
    fun mapSkipsMissingCoordinatesWithoutRenumbering() {
        val doc = JsonParser.parseString("""{"stops":[
            {"lat":31.5,"lng":120.1},{"lat":null,"lng":null},{"lat":31.6,"lng":120.2},
            {"lat":91,"lng":1},{"name":"未知"},{"lat":31.5,"lng":120.1}
        ]}""").asJsonObject
        assertEquals(listOf(1, 3, 6), doc.journeyPoints().map { it.number })
        assertEquals(JourneyPoint(3, 31.6, 120.2), doc.journeyPoints()[1])
    }

    private fun checkRequest(index: Int, path: String, payload: String) {
        val request = requests[index]
        assertEquals("/backend/api/journeys/$path", request.url.encodedPath)
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        assertEquals(JsonParser.parseString(payload), JsonParser.parseString(buffer.readUtf8()))
    }

    @Test
    fun deletionUsesCorrectRevisionAndAcceptsEmptyReply() = runBlocking {
        repeat(3) { replies.addLast("") }
        api.deleteCompose("material", ComposeDeleteBody(1))
        api.deleteDraft("review", DraftDeleteBody(2))
        api.deleteEntry("saved", EntryDeleteBody(3))
        assertEquals(listOf("DELETE", "DELETE", "DELETE"), requests.map { it.method })
        checkRequest(0, "compose-drafts/material", """{"revision":1}""")
        checkRequest(1, "drafts/review", """{"draft_revision":2}""")
        checkRequest(2, "saved", """{"base_revision":3}""")
    }

    @Test
    fun generationReturnsReviewDraft() = runBlocking {
        replies.addLast("""{"text_ai":true,"vision_ai":false}""")
        replies.addLast("""{"id":"job","status":"queued"}""")
        replies.addLast("""{"id":"job","status":"running"}""")
        replies.addLast("""{"id":"job","status":"ready","draft_id":"review"}""")
        val caps = api.capabilities()
        assertEquals(true, caps.text)
        val job = api.generate("material", JourneyGenerateBody(7, "request-test-1234", !caps.vision))
        assertEquals("queued", job.status)
        checkRequest(1, "compose-drafts/material/generate",
            """{"compose_revision":7,"request_id":"request-test-1234","text_only":true}""")
        val states = mutableListOf<String>()
        val repo = JourneyRepo(api)
        val result = repo.awaitJob(job.id) { states.add(it.status) }
        assertEquals(listOf("running", "ready"), states)
        assertEquals("review", result.draftId)
        assertEquals("/backend/api/journeys/jobs/job", requests.last().url.encodedPath)
        replies.addLast("""{"id":"review","revision":1,"document":{"title":"我的一天","stops":[]}}""")
        val draft = repo.getDraft(requireNotNull(result.draftId))
        assertEquals("我的一天", draft.document?.str("title"))
        assertEquals("/backend/api/journeys/drafts/review", requests.last().url.encodedPath)
    }

    @Test
    fun failedGenerationStopsPollingWithoutOpeningDraft() = runBlocking {
        replies.addLast("""{"id":"job","status":"failed","error":"请重试"}""")
        val result = JourneyRepo(api).awaitJob("job") {}
        assertEquals("请重试", result.error)
        assertEquals(null, result.draftId)
        assertEquals(1, requests.size)
    }

    @Test
    fun calendarAndUnfinishedUseSeparateMaterialAndReviewIds() = runBlocking {
        replies.addLast("""{"draft_dates":["2026-12-18"],"unfinished_count":2,"entries":[]}""")
        replies.addLast("""{
            "count":2,"editing":[],"generating":[],
            "material":[{"id":"raw","kind":"material","revision":2,"title":"午餐","media_count":1}],
            "review":[{"id":"review","kind":"review","revision":3,"title":"我的一天","stop_count":2}]
        }""")
        replies.addLast("""{"id":"raw","revision":2,"payload":{"text":"午餐","media_ids":["photo"]}}""")
        val repo = JourneyRepo(api)
        val month = repo.month(java.time.YearMonth.of(2026, 12))
        assertEquals("2026-12-01", requests.first().url.queryParameter("from"))
        assertEquals("2026-12-31", requests.first().url.queryParameter("to"))
        assertEquals(listOf("2026-12-18"), month.draftDates)
        val drafts = repo.unfinished()
        assertEquals(month.unfinished, drafts.count)
        assertEquals(2, drafts.review.single().stopCount)
        val material = drafts.material.single()
        val saved = repo.composeDraft(material.id)
        assertEquals("/backend/api/journeys/compose-drafts/raw", requests.last().url.encodedPath)
        assertEquals(material.revision, saved.revision)
        assertEquals("午餐", saved.payload?.text)
        assertEquals(listOf("photo"), saved.payload?.mediaIds)
    }
}
