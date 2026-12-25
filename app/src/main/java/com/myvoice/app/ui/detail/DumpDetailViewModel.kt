package com.myvoice.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.ai.AiException
import com.myvoice.app.ai.AiFirstOrganizer
import com.myvoice.app.ai.AiProblem
import com.myvoice.app.ai.AiSettings
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * @property canSortWithAi true when the owner can ask the AI to sort this dump now.
 * @property problem why the AI did not sort this dump.
 */
data class DumpDetailState(
    val dump: DumpWithItems,
    val sorting: Boolean,
    val canSortWithAi: Boolean,
    val problem: AiProblem?,
)

class DumpDetailViewModel(
    private val dumpId: Long,
    private val repository: DumpRepository,
    private val organizer: AiFirstOrganizer,
    settings: AiSettings,
) : ViewModel() {
    val state = screenState<DumpDetailState?>(
        combine(repository.observeDump(dumpId), repository.sorting, settings.state) { dump, sorting, ai ->
            dump?.let {
                val hasWords = it.dump.transcript.isNotBlank()
                val isSorting = hasWords && dumpId in sorting
                val canSort = hasWords && !isSorting && ai.active
                DumpDetailState(it, isSorting, canSort, ai.problem.takeIf { canSort })
            }
        },
        initial = null,
    )

    fun sortWithAi() {
        viewModelScope.launch {
            try {
                repository.organizeAgain(dumpId, organizer::organizeWithAi)
            } catch (_: AiException) {
                // The earlier result stays, and the state now carries the problem.
            }
        }
    }

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }

    fun editItem(itemId: Long, kind: ItemKind, text: String, dueAt: Long?, sectionId: Long?) {
        viewModelScope.launch { repository.editItem(itemId, kind, text, dueAt, sectionId) }
    }

    fun setPinned(itemId: Long, pinned: Boolean) {
        viewModelScope.launch { repository.setPinned(itemId, pinned) }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch { repository.deleteItem(itemId) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteDump(dumpId)
            onDeleted()
        }
    }
}
