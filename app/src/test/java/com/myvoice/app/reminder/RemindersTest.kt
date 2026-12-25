package com.myvoice.app.reminder

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.OrganizedItem
import com.myvoice.app.domain.organize.Organizer
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.of("Asia/Dubai")
    private val database = Room.inMemoryDatabaseBuilder<MyVoiceDatabase>(context).setDriver(AndroidSQLiteDriver()).build()
    private var now = at("2026-12-24T14:00")
    private var due: Long? = null

    private val repository = DumpRepository(
        database.dumpDao(),
        object : Organizer {
            override val id = "fake"
            override suspend fun organize(request: OrganizeRequest) =
                OrganizedDump("title", items = listOf(OrganizedItem(ItemKind.TASK, request.transcript, due)))
        },
        clock = { now },
    )
    private val settings = ReminderSettings(context.getSharedPreferences("reminders-test", Context.MODE_PRIVATE))
    private val shown = mutableListOf<String>()
    private var kept = emptySet<Long>()
    private var alarm: Long? = null

    private val reminders = Reminders(
        repository,
        settings,
        wakeUp = { alarm = it },
        notifier = object : ReminderNotifier {
            override fun showTask(task: ItemEntity) {
                shown += task.text
            }

            override fun showReview(openTasks: Int) {
                shown += "review of $openTasks"
            }

            override fun keepOnly(openTaskIds: Set<Long>) {
                kept = openTaskIds
            }
        },
        clock = { now },
        zone = { zone },
    )

    @After
    fun close() = database.close()

    private fun at(time: String) = LocalDateTime.parse(time).atZone(zone).toInstant().toEpochMilli()

    private suspend fun addTask(text: String, dueAt: String): Long {
        due = at(dueAt)
        val dump = repository.capture(text, CaptureSource.TYPED)
        repository.sorting.first { it.isEmpty() }
        return repository.observeDump(dump).first()!!.items.single().id
    }

    @Test
    fun `the alarm is set for the next task and moves on once it has rung`() = runBlocking {
        reminders.check()
        assertNull(alarm)

        addTask("later", "2026-12-24T18:00")
        addTask("first", "2026-12-24T15:00")
        reminders.check()
        assertEquals(at("2026-12-24T15:00"), alarm)

        now = at("2026-12-24T15:00")
        reminders.check()
        reminders.check()
        assertEquals(listOf("first"), shown)
        assertEquals(at("2026-12-24T18:00"), alarm)
    }

    @Test
    fun `reminders the phone held back come as soon as the app runs`() = runBlocking {
        addTask("one", "2026-12-24T15:00")
        addTask("two", "2026-12-25T09:00")
        reminders.check()

        now = at("2026-12-26T08:00")
        reminders.check()
        assertEquals(listOf("one", "two"), shown)
        assertNull(alarm)
    }

    @Test
    fun `finished tasks and times already past when they were set stay quiet`() = runBlocking {
        reminders.check()
        val done = addTask("done", "2026-12-24T15:00")
        now = at("2026-12-24T14:30")
        val late = addTask("late", "2026-12-24T14:20")
        repository.setDone(done, true)

        now = at("2026-12-24T16:00")
        reminders.check()
        assertEquals(emptyList<String>(), shown)
        assertEquals(setOf(late), kept)
    }

    @Test
    fun `a postponed task reminds again`() = runBlocking {
        val id = addTask("call", "2026-12-24T15:00")
        reminders.check()
        now = at("2026-12-24T15:00")
        reminders.check()
        repository.setDue(id, at("2026-12-24T16:00"))
        reminders.check()
        assertEquals(at("2026-12-24T16:00"), alarm)

        now = at("2026-12-24T16:00")
        reminders.check()
        assertEquals(listOf("call", "call"), shown)
    }

    @Test
    fun `the daily review comes every day at its time, and not hours late`() = runBlocking {
        settings.setReview(ReviewChoice(enabled = true, time = LocalTime.of(21, 0)))
        addTask("someday", "2027-02-01T09:00")
        reminders.check()
        assertEquals(at("2026-12-24T21:00"), alarm)

        now = at("2026-12-24T21:00")
        reminders.check()
        reminders.check()
        assertEquals(listOf("review of 1"), shown)
        assertEquals(at("2026-12-25T21:00"), alarm)

        now = at("2026-12-26T09:00")
        reminders.check()
        assertEquals(listOf("review of 1"), shown)
        assertEquals(at("2026-12-26T21:00"), alarm)
    }
}
