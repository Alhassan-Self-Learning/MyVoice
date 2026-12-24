package com.myvoice.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryFilter(val kind: ItemKind? = null, val query: String = "")

class LibraryViewModel(private val repository: DumpRepository) : ViewModel() {
    private val _filter = MutableStateFlow(LibraryFilter())
    val filter = _filter.asStateFlow()

    /** Null until the first result arrives. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val items = screenState<List<ItemEntity>?>(
        _filter.flatMapLatest { repository.observeItems(it.kind, it.query) },
        initial = null,
    )

    fun setQuery(query: String) = _filter.update { it.copy(query = query) }

    fun setKind(kind: ItemKind?) = _filter.update { it.copy(kind = kind) }

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }
}
