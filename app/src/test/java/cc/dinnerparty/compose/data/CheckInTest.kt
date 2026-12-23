package cc.dinnerparty.compose.data

import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.apis.PlaceApi
import cc.dinnerparty.compose.api.model.CheckInFix
import cc.dinnerparty.compose.data.repo.CheckInDraft
import cc.dinnerparty.compose.data.repo.CheckInRepo
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CheckInTest {
    private val requests = mutableListOf<Request>()
    private val replies = ArrayDeque<Pair<Int, String>>()
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        requests.add(chain.request())
        val (status, reply) = replies.removeFirst()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(status).message("test").body(reply.toResponseBody()).build()
    }.build()
    private val repo = CheckInRepo(
        Retrofit.Builder().baseUrl("https://example.invalid/backend/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(PlaceApi::class.java)
    )

    private fun fix() = CheckInFix(30.0, 120.0, 50f, System.currentTimeMillis())

    private fun payload(index: Int) = JsonParser.parseString(Buffer().apply {
        (requests[index].body as MultipartBody).part(0).body.writeTo(this)
    }.readUtf8()).asJsonObject

    @Test
    fun locationBounds() {
        val fix = fix()
        assertTrue(fix.isFresh(fix.timestamp + 10_000))
        assertFalse(fix.isFresh(fix.timestamp - 1))
        assertFalse(fix.isFresh(fix.timestamp + 10_001))
        assertFalse(fix.copy(accuracy = 0f).isFresh(fix.timestamp))
        assertFalse(fix.copy(accuracy = 50.1f).isFresh(fix.timestamp))
    }

    @Test
    fun optionalFieldsAndNativeFix() = runBlocking {
        replies.add(200 to """{"id":"ok"}""")
        val result = repo.submit(42, CheckInDraft(), fix(), false)
        assertFalse(result!!.canRetry(null))
        assertEquals("/backend/places/42/check-ins", requests.single().url.encodedPath)
        assertEquals("POST", requests.single().method)
        val body = payload(0)
        assertTrue(body["score"].isJsonNull)
        assertEquals("", body["description"].asString)
        val location = body["fix"].asJsonObject
        assertEquals("GCJ-02", location["coordSystem"].asString)
        assertEquals("native", location["source"].asString)
        assertTrue(body["sent_at"].asLong >= location["timestamp"].asLong)
        assertEquals(1, (requests.single().body as MultipartBody).size)
    }

    @Test
    fun ratingReplayKeepsPhotosAndId() = runBlocking {
        val draft = CheckInDraft("推荐", 4, List(3) { byteArrayOf(it.toByte()) })
        replies.add(200 to """{"id":"one","rating_saved":false,"reviews":{"photos":"pending"}}""")
        replies.add(200 to """{"id":"one","rating_saved":true}""")
        val first = repo.submit(42, draft, fix(), false)!!
        assertTrue(first.canRetry(4))
        assertFalse(first.copy(ratingRetryable = false).canRetry(4))
        assertEquals("pending", first.reviews?.get("photos"))
        assertFalse(repo.submit(42, draft, null, true)!!.canRetry(4))
        for (request in requests) {
            val parts = (request.body as MultipartBody).parts
            assertEquals(4, parts.size)
            assertTrue(parts.first().headers!!["Content-Disposition"]!!.contains("name=\"payload\""))
            parts.drop(1).forEach {
                assertTrue(it.headers!!["Content-Disposition"]!!.contains("name=\"photos\""))
            }
        }
        assertEquals("推荐", payload(1)["description"].asString)
        assertEquals(4, payload(1)["score"].asInt)
        assertEquals(payload(0)["request_id"], payload(1)["request_id"])
        assertFalse(payload(1).has("fix"))
        assertFalse(payload(1).has("sent_at"))
        assertNotEquals(draft.requestId, CheckInDraft("改动").requestId)
    }

    @Test
    fun replayRequestsNewFixOnlyWithoutReceipt() = runBlocking {
        val invalid = 400 to """{"code":"CHECK_IN_LOCATION_INVALID","error":"定位过期"}"""
        replies.add(invalid)
        replies.add(invalid)
        val draft = CheckInDraft()
        assertNull(repo.submit(42, draft, null, false))
        val error = runCatching { repo.submit(42, draft, null, true) }.exceptionOrNull()
        assertEquals("定位过期", (error as ApiException).serverMessage)
    }

    @Test
    fun rejectionKeepsServerMessage() = runBlocking {
        replies.add(409 to """{"code":"CHECK_IN_DUPLICATE","error":"今天已经在这里打过卡了"}""")
        val error = runCatching { repo.submit(42, CheckInDraft(), fix(), false) }.exceptionOrNull()
        assertEquals("今天已经在这里打过卡了", (error as ApiException).serverMessage)
    }

    @Test
    fun successRequiresReceiptId() = runBlocking {
        replies.add(200 to "{}")
        assertTrue(runCatching { repo.submit(42, CheckInDraft(), fix(), false) }.isFailure)
    }
}
