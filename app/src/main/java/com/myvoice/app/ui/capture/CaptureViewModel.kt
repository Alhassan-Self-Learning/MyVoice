package com.myvoice.app.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.voice.VoiceCapture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CaptureState(val saving: Boolean = false, val savedDumpId: Long? = null)

class CaptureViewModel(
    private val repository: DumpRepository,
    /** Shared with the whole app, because listening goes on after this screen is gone. */
    val voice: VoiceCapture,
    private val source: CaptureSource = CaptureSource.VOICE,
) : ViewModel() {
    private val _state = MutableStateFlow(CaptureState())
    val state = _state.asStateFlow()

    fun listen() = voice.start(source)

    /** Saves a typed dump. */
    fun save(text: String) {
        if (text.isBlank() || _state.value.saving) return
        _state.value = CaptureState(saving = true)
        viewModelScope.launch {
            val id = repository.capture(text, CaptureSource.TYPED)
            _state.value = CaptureState(saving = true, savedDumpId = id)
        }
    }
}
