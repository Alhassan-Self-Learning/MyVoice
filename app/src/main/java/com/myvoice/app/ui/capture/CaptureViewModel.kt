package com.myvoice.app.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.domain.CaptureSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CaptureState(val saving: Boolean = false, val savedDumpId: Long? = null)

class CaptureViewModel(private val repository: DumpRepository) : ViewModel() {
    private val _state = MutableStateFlow(CaptureState())
    val state = _state.asStateFlow()

    fun save(text: String) {
        if (text.isBlank() || _state.value.saving) return
        _state.value = CaptureState(saving = true)
        viewModelScope.launch {
            val id = repository.capture(text, CaptureSource.TYPED)
            _state.value = CaptureState(saving = true, savedDumpId = id)
        }
    }
}
