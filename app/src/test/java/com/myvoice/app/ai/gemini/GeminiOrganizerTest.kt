package com.myvoice.app.ai.gemini

import com.myvoice.app.ai.AiException
import com.myvoice.app.ai.AiProblem
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.organize.OrganizeRequest
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Talks to a local stand-in for Google, so it shows what the app does, not what Gemini does. */
class GeminiOrganizerTest {
    private val server = MockWebServer()
    private val zone = ZoneId.of("Asia/Dubai")
    private val request = OrganizeRequest(
        transcript = "لازم أكلم الـ bank بكرة الساعة 5",
        capturedAt = at("2026-12-24T22:15"),
        languageTag = "ar",
        zone = zone,
    )

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun organizer(key: String? = "test-key") =
        GeminiOrganizer(GeminiApi(server.url("/").toString().trimEnd('/'), retryDelayMs = 0)) { key }

    private fun at(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    private fun answer(text: String, finishReason: String = "STOP") = buildJsonObject {
        put("candidates", buildJsonArray {
            add(buildJsonObject {
                put("finishReason", finishReason)
                put("content", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", "thinking"); put("thought", true) })
                        add(buildJsonObject { put("text", text) })
                    })
                })
            })
        })
        put("modelVersion", "whatever")
    }.toString()

    private fun respond(code: Int, body: String) = server.enqueue(MockResponse(code = code, body = body))

    private fun organize() = runBlocking { organizer().organize(request) }

    private fun problem() = assertThrows(AiException::class.java) { organize() }.problem

    @Test
    fun `reads kinds, times and tags from the answer`() {
        respond(
            200,
            answer(
                """{"title":"البنك","summary":" ","items":[
                    {"kind":"TASK","text":" اتصل بالـ bank ","due":"2026-12-25T17:00","tags":["#Money","money",""]},
                    {"kind":"JOURNAL","text":"I feel good","due":"2026-12-25T17:00"},
                    {"kind":"SOMETHING","text":"Odd kind"},
                    {"kind":"TASK","text":"Bad time","due":"soon"},
                    {"kind":"TASK","text":"Only a day","due":"2026-12-26"},
                    {"kind":"NOTE","text":"  "}]}""",
            ),
        )

        val dump = organize()

        assertEquals("البنك", dump.title)
        assertNull(dump.summary)
        assertEquals(
            listOf(ItemKind.TASK, ItemKind.JOURNAL, ItemKind.NOTE, ItemKind.TASK, ItemKind.TASK),
            dump.items.map { it.kind },
        )
        assertEquals("اتصل بالـ bank", dump.items[0].text)
        assertEquals(listOf("money"), dump.items[0].tags)
        assertEquals(
            listOf(at("2026-12-25T17:00"), null, null, null, at("2026-12-26T09:00")),
            dump.items.map { it.dueAt },
        )
    }

    @Test
    fun `sends the words with the time they were said, and the key only in a header`() {
        respond(200, answer("""{"title":"t","items":[{"kind":"NOTE","text":"x"}]}"""))

        runBlocking { organizer().organize(request.copy(kept = listOf("Buy milk"))) }

        val sent = server.takeRequest()
        assertEquals("/v1beta/models/gemini-3.8-flash:generateContent", sent.url.encodedPath)
        assertEquals("test-key", sent.headers["x-goog-api-key"])
        assertFalse("test-key" in sent.url.toString())
        val body = Json.parseToJsonElement(sent.body!!.utf8()).jsonObject
        assertFalse("test-key" in body.toString())
        val input = Json.parseToJsonElement(body.firstText()).jsonObject
        assertEquals(request.transcript, input["words"]!!.jsonPrimitive.content)
        assertEquals("Thursday 2026-12-24T22:15", input["spokenAt"]!!.jsonPrimitive.content)
        assertEquals("Asia/Dubai", input["timeZone"]!!.jsonPrimitive.content)
        assertEquals("Buy milk", input["alreadySaved"]!!.jsonArray.single().jsonPrimitive.content)
        assertFalse("sections" in input)
        assertFalse(""""section"""" in body.getValue("generationConfig").toString())
    }

    @Test
    fun `offers the owner's sections and accepts no others`() {
        respond(
            200,
            answer(
                """{"title":"t","items":[{"kind":"NOTE","text":"a","section":"الجامعة"},
                    {"kind":"NOTE","text":"b","section":"Invented"},{"kind":"NOTE","text":"c"}]}""",
            ),
        )

        val dump = runBlocking { organizer().organize(request.copy(sections = listOf("الجامعة", "Work"))) }

        assertEquals(listOf("الجامعة", null, null), dump.items.map { it.section })
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        val input = Json.parseToJsonElement(body.firstText()).jsonObject
        assertEquals(listOf("الجامعة", "Work"), input["sections"]!!.jsonArray.map { it.jsonPrimitive.content })
        val schema = body.getValue("generationConfig").toString()
        assertTrue(""""section":{"type":"string","enum":["الجامعة","Work"]}""" in schema)
    }

    private fun JsonObject.firstText() = getValue("contents").jsonArray[0].jsonObject
        .getValue("parts").jsonArray[0].jsonObject.getValue("text").jsonPrimitive.content

    @Test
    fun `tells the owner's problems apart`() {
        respond(400, """{"error":{"code":400,"details":[{"reason":"API_KEY_INVALID"}]}}""")
        assertEquals(AiProblem.KEY_REJECTED, problem())
        respond(403, "{}")
        assertEquals(AiProblem.KEY_REJECTED, problem())
        respond(429, "{}")
        assertEquals(AiProblem.LIMIT_REACHED, problem())
        respond(400, """{"error":{"code":400,"status":"FAILED_PRECONDITION"}}""")
        assertEquals(AiProblem.UNAVAILABLE, problem())
    }

    @Test
    fun `refuses answers it can't trust`() {
        respond(200, """{"promptFeedback":{"blockReason":"SAFETY"}}""")
        assertEquals(AiProblem.BLOCKED, problem())
        respond(200, answer("{}", finishReason = "SAFETY"))
        assertEquals(AiProblem.BLOCKED, problem())
        respond(200, answer("""{"title":"t","items":[{"kind":"NOTE","te""", finishReason = "MAX_TOKENS"))
        assertEquals(AiProblem.BAD_ANSWER, problem())
        respond(200, answer("Sure! Here is your list"))
        assertEquals(AiProblem.BAD_ANSWER, problem())
        respond(200, answer("""{"title":"t","items":[]}"""))
        assertEquals(AiProblem.BAD_ANSWER, problem())
        respond(200, "<html>")
        assertEquals(AiProblem.BAD_ANSWER, problem())
    }

    @Test
    fun `tries a busy server once more`() {
        respond(503, "{}")
        respond(200, answer("""{"title":"t","items":[{"kind":"NOTE","text":"x"}]}"""))
        assertEquals("x", organize().items.single().text)

        respond(503, "{}")
        respond(503, "{}")
        assertEquals(AiProblem.UNAVAILABLE, problem())
    }

    @Test
    fun `moves to the newest model when this one is retired`() {
        respond(404, "{}")
        respond(200, answer("""{"title":"t","items":[{"kind":"NOTE","text":"x"}]}"""))

        assertEquals("x", organize().items.single().text)
        server.takeRequest()
        assertEquals("/v1beta/models/gemini-flash-latest:generateContent", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `no connection and no key are reported`() {
        server.close()
        assertEquals(AiProblem.OFFLINE, problem())

        val e = assertThrows(AiException::class.java) { runBlocking { organizer(key = null).organize(request) } }
        assertEquals(AiProblem.NO_KEY, e.problem)
    }

    @Test
    fun `checking a key sends no words`() = runBlocking {
        respond(200, "{}")

        GeminiApi(server.url("/").toString().trimEnd('/')).checkKey("test-key")

        val sent = server.takeRequest()
        assertEquals("GET", sent.method)
        assertTrue(sent.body == null || sent.body!!.size == 0)
    }
}
