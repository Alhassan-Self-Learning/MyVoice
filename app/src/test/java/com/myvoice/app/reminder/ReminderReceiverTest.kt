package com.myvoice.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.ClipboardManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.domain.ItemKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** From a sorted task to its reminder and its buttons, with the parts the real app uses. */
@RunWith(AndroidJUnit4::class)
class ReminderReceiverTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val repository = (app as MyVoiceApplication).container.dumpRepository
    private val notifications = app.getSystemService(NotificationManager::class.java)

    @Before
    fun allowNotifications() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    private suspend fun taskDueIn(minutes: Int): ItemEntity = withTimeout(10_000) {
        val dump = repository.capture("I need to buy milk in $minutes minutes", CaptureSource.TYPED)
        repository.observeDump(dump).first { it!!.items.isNotEmpty() }!!.items.single()
    }

    private suspend fun taskIs(id: Long, condition: (ItemEntity?) -> Boolean) = withTimeout(10_000) {
        repository.observeOpenTasks().first { tasks -> condition(tasks.find { it.id == id }) }
    }

    private fun remind(task: ItemEntity): Notification {
        ReminderNotifications(app).showTask(task)
        return notifications.activeNotifications.single { it.tag == taskTag(task.id) }.notification
    }

    private fun Notification.tap(label: String) {
        actions.single { it.title == label }.actionIntent.send()
        shadowOf(app.mainLooper).idle()
    }

    @Test
    fun `a new task with a time sets an exact alarm by itself`() = runBlocking {
        val task = taskDueIn(20)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        withTimeout(10_000) { while (alarms.peekNextScheduledAlarm()?.triggerAtMs != task.dueAt) kotlinx.coroutines.delay(20) }
        assertTrue(alarms.peekNextScheduledAlarm()!!.isAllowWhileIdle)
    }

    @Test
    fun `a reminder can finish, postpone and copy its task`() = runBlocking {
        val task = taskDueIn(20)
        val reminder = remind(task)
        assertEquals("Buy milk in 20 minutes", reminder.extras.getString(Notification.EXTRA_TITLE))

        reminder.tap("Copy")
        val copied = app.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text
        assertTrue(copied.startsWith("Buy milk"))
        assertEquals(1, notifications.activeNotifications.size)

        reminder.tap("In 1 hour")
        taskIs(task.id) { it!!.dueAt!! > task.dueAt!! + 30 * 60_000 }

        reminder.tap("Done")
        taskIs(task.id) { it == null }
        Unit
    }

    @Test
    fun `a locked phone does not show the words`() {
        val task = ItemEntity(7, 3, ItemKind.TASK, "Private words", 0, dueAt = 1_000, createdAt = 0, updatedAt = 0)
        val reminder = remind(task)
        assertEquals(Notification.VISIBILITY_PRIVATE, reminder.visibility)
        assertFalse(reminder.publicVersion.extras.toString().contains("Private"))

        val opened = shadowOf(reminder.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, opened.component!!.className)
    }
}
