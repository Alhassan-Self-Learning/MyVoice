package com.myvoice.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.ui.screenState
import kotlinx.coroutines.launch

class DumpDetailViewModel(private val dumpId: Long, private val repository: DumpRepository) : ViewModel() {
    val dump = screenState<DumpWithItems?>(repository.observeDump(dumpId), initial = null)

    fun setDone(itemId: Long, done: Boolean) {
        viewModelScope.launch { repository.setDone(itemId, done) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteDump(dumpId)
            onDeleted()
        }
    }
}
