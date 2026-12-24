package com.myvoice.app.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.myvoice.app.MainActivity
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.ui.components.copyText
import com.myvoice.app.ui.components.fullDueText

internal const val TASK_NOTIFICATION = 2
private const val REVIEW_NOTIFICATION = 3
private const val REVIEW_REQUEST = -1
private const val TASK_TAG = "task-"
private const val TASK_CHANNEL = "reminders"
private const val REVIEW_CHANNEL = "review"

internal fun taskTag(taskId: Long) = "$TASK_TAG$taskId"

/** The reminders the owner sees. On a locked phone they don't show the words, unless the owner allows that. */
class ReminderNotifications(private val context: Context) : ReminderNotifier {
    private val notifications = NotificationManagerCompat.from(context)

    override fun showTask(task: ItemEntity) {
        val dueAt = task.dueAt ?: return
        val open = PendingIntent.getActivity(
            context,
            task.id.hashCode(),
            MainActivity.openDump(context, task.dumpId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val copy = task.copyText { fullDueText(context, it) }
        val notification = NotificationCompat.Builder(context, TASK_CHANNEL)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(task.text)
            .setContentText(fullDueText(context, dueAt))
            .setStyle(NotificationCompat.BigTextStyle().setBigContentTitle(task.text).bigText(fullDueText(context, dueAt)))
            .setWhen(dueAt)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(withoutWords(TASK_CHANNEL, R.string.reminder_hidden))
            .addAction(0, context.getString(R.string.action_done), ReminderReceiver.taskIntent(context, ReminderReceiver.ACTION_DONE, task.id))
            .addAction(0, context.getString(R.string.reminder_later), ReminderReceiver.taskIntent(context, ReminderReceiver.ACTION_LATER, task.id))
            .addAction(0, context.getString(R.string.action_copy), ReminderReceiver.taskIntent(context, ReminderReceiver.ACTION_COPY, task.id, copy))
            .build()
        show(taskTag(task.id), TASK_NOTIFICATION, notification)
    }

    override fun showReview(openTasks: Int) {
        val open = PendingIntent.getActivity(
            context,
            // Android tells these apart by number only, and the tasks use their ids.
            REVIEW_REQUEST,
            MainActivity.openReview(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, REVIEW_CHANNEL)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(context.getString(R.string.review_title))
            .setContentText(context.resources.getQuantityString(R.plurals.review_open_tasks, openTasks, openTasks))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        show(null, REVIEW_NOTIFICATION, notification)
    }

    override fun keepOnly(openTaskIds: Set<Long>) {
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id == TASK_NOTIFICATION }
            .filter { it.tag?.removePrefix(TASK_TAG)?.toLongOrNull() !in openTaskIds }
            .forEach { notifications.cancel(it.tag, it.id) }
    }

    private fun withoutWords(channel: String, title: Int): Notification =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(context.getString(title))
            .build()

    // canNotify() asks for the permission.
    @SuppressLint("MissingPermission")
    private fun show(tag: String?, id: Int, notification: Notification) {
        createChannels()
        if (context.canNotify()) notifications.notify(tag, id, notification)
    }

    /** Created again each time, so that the names follow the phone's language. */
    private fun createChannels() = context.getSystemService(NotificationManager::class.java).createNotificationChannels(
        listOf(
            NotificationChannel(TASK_CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(REVIEW_CHANNEL, context.getString(R.string.review_title), NotificationManager.IMPORTANCE_DEFAULT),
        ),
    )
}

/** Whether the owner lets the app show notifications at all. */
fun Context.canNotify(): Boolean {
    val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    return allowed && NotificationManagerCompat.from(this).areNotificationsEnabled()
}
