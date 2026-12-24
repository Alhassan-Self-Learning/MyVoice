package com.myvoice.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TodayState(
    val loading: Boolean = true,
    val openTasks: List<ItemEntity> = emptyList(),
    val recentDumps: List<DumpWithItems> = emptyList(),
)

class TodayViewModel(private val repository: DumpRepository) : ViewModel() {
    val state = screenState(
        combine(repository.observeOpenTasks(), repository.observeRecentDumps()) { tasks, dumps ->
            TodayState(loading = false, openTasks = tasks, recentDumps = dumps)
        },
        initial = TodayState(),
    )

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }
}
