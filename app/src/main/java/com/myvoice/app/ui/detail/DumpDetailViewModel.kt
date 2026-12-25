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
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                // Once the owner has changed every note there is nothing left that sorting may replace.
                val sortable = it.items.isEmpty() || it.items.any { item -> item.updatedAt <= item.createdAt }
                val canSort = hasWords && !isSorting && ai.active && sortable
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

    /** Waits until it is saved, so that quick typing is saved in the right order, and finishes even when the screen closes. */
    suspend fun saveText(itemId: Long, text: String) = withContext(NonCancellable) { repository.setText(itemId, text) }

    fun setKind(itemId: Long, kind: ItemKind, dueAt: Long?) {
        viewModelScope.launch { repository.setKind(itemId, kind, dueAt) }
    }

    fun setDue(itemId: Long, dueAt: Long?) {
        viewModelScope.launch { repository.setDue(itemId, dueAt) }
    }

    fun setColor(itemId: Long, color: NoteColor?) {
        viewModelScope.launch { repository.setColor(itemId, color) }
    }

    fun setSection(itemId: Long, sectionId: Long?) {
        viewModelScope.launch { repository.setSection(itemId, sectionId) }
    }

    fun putInNewSection(itemId: Long, name: String) {
        viewModelScope.launch { repository.setSection(itemId, repository.addSection(name)) }
    }

    fun keepAsNote() {
        viewModelScope.launch { repository.keepAsNote(dumpId) }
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
