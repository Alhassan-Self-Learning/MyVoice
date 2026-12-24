package com.myvoice.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

data class TodayState(
    val loading: Boolean = true,
    val openTasks: List<ItemEntity> = emptyList(),
    val recentDumps: List<DumpWithItems> = emptyList(),
)

class TodayViewModel(private val repository: DumpRepository) : ViewModel() {
    private val shown = MutableStateFlow(PAGE)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state = screenState(
        combine(repository.observeOpenTasks(), shown.flatMapLatest(repository::observeRecentDumps)) { tasks, dumps ->
            TodayState(loading = false, openTasks = tasks, recentDumps = dumps)
        },
        initial = TodayState(),
    )

    /** Shows older dumps too. Does nothing once all of them are there. */
    fun showMore() {
        if (state.value.recentDumps.size == shown.value) shown.value += PAGE
    }

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }

    private companion object {
        const val PAGE = 20
    }
}
