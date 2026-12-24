package com.myvoice.app.reminder

import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.ItemEntity
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Wakes the app once, at the given time. A new time replaces the one before; null means never. */
fun interface WakeUp {
    fun at(time: Long?)
}

interface ReminderNotifier {
    fun showTask(task: ItemEntity)
    fun showReview(openTasks: Int)

    /** Takes away the reminders of tasks that are not in [openTaskIds]. */
    fun keepOnly(openTaskIds: Set<Long>)
}

/**
 * Reminds of tasks when their time comes, and of the daily review.
 *
 * There is only ever one alarm, for whatever comes next. [check] shows everything that came due since
 * the last check, so a reminder the phone held back appears as soon as the app runs again.
 */
class Reminders(
    private val repository: DumpRepository,
    private val settings: ReminderSettings,
    private val wakeUp: WakeUp,
    private val notifier: ReminderNotifier,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val mutex = Mutex()

    /** Checks now and after every change to the tasks or the settings. */
    fun start(scope: CoroutineScope) = scope.launch {
        combine(repository.observeOpenTasks().map(::remindable), settings.review, ::Pair).collect { check() }
    }

    suspend fun check() = mutex.withLock {
        val now = clock()
        val tasks = repository.observeOpenTasks().first()
        val since = minOf(settings.checkedUntil ?: now, now)
        val dueTasks = remindable(tasks)
        notifier.keepOnly(tasks.mapTo(HashSet()) { it.id })
        dueTasks.filter { it.dueAt!! in since + 1..now }.forEach(notifier::showTask)

        val review = settings.review.value
        val lastReview = reviewAround(now, daysLater = 0).takeIf { it <= now } ?: reviewAround(now, daysLater = -1)
        // A review from hours ago is old news.
        if (review.enabled && lastReview > since && now - lastReview < REVIEW_WINDOW_MS) notifier.showReview(tasks.size)
        settings.checkedUntil = now

        val nextReview = reviewAround(now, daysLater = 0).takeIf { it > now } ?: reviewAround(now, daysLater = 1)
        wakeUp.at(listOfNotNull(dueTasks.mapNotNull { it.dueAt }.filter { it > now }.minOrNull(), nextReview.takeIf { review.enabled }).minOrNull())
    }

    private fun reviewAround(now: Long, daysLater: Long): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone()).toLocalDate()
        return today.plusDays(daysLater).atTime(settings.review.value.time).atZone(zone()).toInstant().toEpochMilli()
    }

    /** A time that was already past when the owner or the sorting set it needs no reminder. */
    private fun remindable(tasks: List<ItemEntity>) = tasks.filter { task -> task.dueAt.let { it != null && it > task.updatedAt } }

    private companion object {
        const val REVIEW_WINDOW_MS = 3 * 60 * 60_000L
    }
}
