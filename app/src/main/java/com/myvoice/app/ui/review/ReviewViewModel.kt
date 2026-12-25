package com.myvoice.app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.screenState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * @property due open tasks for today or an earlier day.
 * @property undated open tasks without a day.
 * @property caught everything caught today, for copying the day.
 */
data class ReviewState(
    val due: List<ItemEntity> = emptyList(),
    val undated: List<ItemEntity> = emptyList(),
    val caught: List<ItemEntity> = emptyList(),
    val doneToday: Int = 0,
) {
    /** Thoughts from today that ask for nothing. */
    val thoughts get() = caught.filter { it.kind != ItemKind.TASK }
}

/** The end of the day: what is left to do, and what was on the owner's mind. */
class ReviewViewModel(
    private val repository: DumpRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: LocalDate = LocalDate.now(zone),
) : ViewModel() {
    /** Null until the first result arrives. */
    val state = screenState<ReviewState?>(
        combine(
            repository.observeOpenTasks(),
            repository.observeCaughtSince(startOf(today)),
            repository.observeDoneSince(startOf(today)),
        ) { tasks, caught, done ->
            val tomorrow = startOf(today.plusDays(1))
            ReviewState(
                due = tasks.filter { task -> task.dueAt.let { it != null && it < tomorrow } },
                undated = tasks.filter { it.dueAt == null },
                caught = caught,
                doneToday = done,
            )
        },
        initial = null,
    )

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }

    /** Moves a task to tomorrow, at the same time of day if it had one. */
    fun moveToTomorrow(task: ItemEntity) {
        val time = task.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() } ?: MORNING
        val dueAt = today.plusDays(1).atTime(time).atZone(zone).toInstant().toEpochMilli()
        viewModelScope.launch { repository.setDue(task.id, dueAt) }
    }

    private fun startOf(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        val MORNING: LocalTime = LocalTime.of(9, 0)
    }
}
