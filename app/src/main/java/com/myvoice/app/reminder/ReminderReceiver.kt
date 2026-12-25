package com.myvoice.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.myvoice.app.MyVoiceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs when the alarm goes off, when a button of a reminder is tapped, and when Android has dropped
 * the alarm: after a restart, an update of the app or a change of the clock.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as MyVoiceApplication).container
        val taskId = intent.getLongExtra(TASK_ID, 0)
        if (intent.action == ACTION_COPY) {
            // The reminder stays, because copying it doesn't finish it.
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("MyVoice", intent.getStringExtra(TASK_TEXT)))
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_DONE -> container.dumpRepository.setDone(taskId, true)
                    ACTION_LATER -> container.dumpRepository.setDue(taskId, System.currentTimeMillis() + LATER_MS)
                }
                if (taskId > 0) NotificationManagerCompat.from(context).cancel(taskTag(taskId), TASK_NOTIFICATION)
                container.reminders.check()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.myvoice.app.TASK_DONE"
        const val ACTION_LATER = "com.myvoice.app.TASK_LATER"
        const val ACTION_COPY = "com.myvoice.app.TASK_COPY"
        private const val ACTION_CHECK = "com.myvoice.app.CHECK_REMINDERS"
        private const val TASK_ID = "task_id"
        private const val TASK_TEXT = "task_text"
        private const val LATER_MS = 60 * 60_000L

        fun taskIntent(context: Context, action: String, taskId: Long, text: String? = null): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                taskId.hashCode(),
                Intent(context, ReminderReceiver::class.java)
                    .setAction(action)
                    .putExtra(TASK_ID, taskId)
                    .putExtra(TASK_TEXT, text),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** Sets the one alarm of the app. */
        fun wakeUp(context: Context) = WakeUp { time ->
            val alarms = context.getSystemService(AlarmManager::class.java)
            val check = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, ReminderReceiver::class.java).setAction(ACTION_CHECK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            when {
                time == null -> alarms.cancel(check)
                // The permission is part of installing the app, but Android 12 lets the owner take it back.
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms() ->
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, check)
                else -> alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, check)
            }
        }
    }
}
