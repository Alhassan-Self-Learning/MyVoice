package com.myvoice.app.ui.capture

import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.VoiceWave
import com.myvoice.app.ui.theme.voice
import com.myvoice.app.voice.SpeechLanguage
import com.myvoice.app.voice.VoiceCapture
import com.myvoice.app.voice.VoiceNotice
import com.myvoice.app.voice.VoicePhase
import com.myvoice.app.voice.VoiceState

/** The microphone is on: the words as they are said, over the voice line. */
@Composable
fun ListeningScreen(voice: VoiceCapture, onType: () -> Unit) {
    val state by voice.state.collectAsStateWithLifecycle()
    val listening = state.phase == VoicePhase.LISTENING
    val haptics = LocalHapticFeedback.current
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    // Felt without looking, for example when the power button started it.
    LaunchedEffect(listening) { if (listening) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.voice.onListening) {
        Column(if (listening) Modifier.fillMaxSize().keepScreenOn() else Modifier.fillMaxSize()) {
            Header(
                state = state,
                onType = onType,
                onDiscard = {
                    if (state.hasWords || state.notice == VoiceNotice.RECORDING_ONLY) {
                        confirmDiscard = true
                    } else {
                        voice.discard()
                    }
                },
            )
            LanguageSwitch(
                selected = state.language,
                onSelect = voice::setLanguage,
                modifier = Modifier.padding(start = 20.dp, top = 12.dp),
            )
            state.notice?.let {
                Text(
                    stringResource(it.text),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
            Words(state, Modifier.weight(1f))
            Wave(
                voice = voice,
                listening = listening,
                // Gives way first on a low screen, so that the buttons always fit.
                modifier = Modifier
                    .weight(0.45f, fill = false)
                    .heightIn(max = 190.dp)
                    .fillMaxSize()
                    .padding(vertical = 6.dp),
            )
            Controls(
                state = state,
                onPause = voice::pause,
                onResume = voice::resume,
                onDone = voice::finish,
            )
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.voice_discard_title)) },
            text = { Text(stringResource(R.string.voice_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        voice.discard()
                    },
                ) { Text(stringResource(R.string.action_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private val VoiceNotice.text: Int
    get() = when (this) {
        VoiceNotice.RECORDING_ONLY -> R.string.voice_recording_only
        VoiceNotice.MICROPHONE_BUSY -> R.string.voice_microphone_busy
        VoiceNotice.LONG_SILENCE -> R.string.voice_long_silence
    }

@Composable
private fun Header(state: VoiceState, onType: () -> Unit, onDiscard: () -> Unit) {
    Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    when (state.phase) {
                        VoicePhase.PAUSED -> R.string.voice_paused
                        VoicePhase.FINISHING, VoicePhase.FINISHED -> R.string.voice_saving
                        else -> R.string.voice_listening
                    },
                ),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.semantics { heading() },
            )
            Clock(state)
        }
        if (state.hasWords) {
            CopyButton(state.settled + " " + state.guess, tint = LocalContentColor.current)
        } else if (state.notice != VoiceNotice.RECORDING_ONLY) {
            IconButton(onClick = onType) {
                Icon(painterResource(R.drawable.ic_keyboard), stringResource(R.string.action_type))
            }
        }
        IconButton(onClick = onDiscard) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_discard))
        }
    }
}

@Composable
private fun Clock(state: VoiceState) {
    var seconds by remember { mutableLongStateOf(0) }
    LaunchedEffect(state.listenedMs, state.listeningSince) {
        do {
            seconds = state.elapsed(SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1_000
            withInfiniteAnimationFrameMillis {}
        } while (state.listeningSince != null)
    }
    Text(DateUtils.formatElapsedTime(seconds), style = MaterialTheme.typography.bodyLarge)
}

/** One tap changes the spoken language. Each name is in its own language, so it never needs translating. */
@Composable
private fun LanguageSwitch(selected: SpeechLanguage, onSelect: (SpeechLanguage) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.voice
    Row(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.listeningQuiet)
            .selectableGroup(),
    ) {
        SpeechLanguage.entries.forEach { language ->
            val isSelected = language == selected
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (isSelected) colors.listeningAction else Color.Transparent)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(language) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    language.ownName,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) colors.onListeningAction else colors.onListening,
                )
            }
        }
    }
}

@Composable
private fun Words(state: VoiceState, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Content)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
        // Reversed, so that it stays at the newest words while they arrive.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            if (state.hasWords) {
                Text(
                    buildAnnotatedString {
                        append(state.settled)
                        if (state.settled.isNotEmpty() && state.guess.isNotEmpty()) append(' ')
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(state.guess) }
                    },
                    style = style,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (state.phase == VoicePhase.LISTENING && state.notice == null) {
                Text(stringResource(R.string.voice_hint), style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

@Composable
private fun Wave(voice: VoiceCapture, listening: Boolean, modifier: Modifier = Modifier) {
    val level by voice.level.collectAsStateWithLifecycle()
    val shown = animateFloatAsState(
        // Never quite flat while listening, to show that the microphone is on.
        targetValue = if (listening) level.coerceAtLeast(0.08f) else 0f,
        animationSpec = tween(140),
        label = "level",
    )
    VoiceWave(level = { shown.value }, modifier = modifier)
}

@Composable
private fun Controls(state: VoiceState, onPause: () -> Unit, onResume: () -> Unit, onDone: () -> Unit) {
    val colors = MaterialTheme.voice
    val paused = state.phase == VoicePhase.PAUSED
    val enabled = paused || state.phase == VoicePhase.LISTENING
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = if (paused) onResume else onPause,
            enabled = enabled,
            shape = MaterialTheme.shapes.large,
            colors = listeningButtonColors(colors.listeningQuiet, colors.onListening),
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier
                .weight(1f)
                .height(76.dp),
        ) {
            Text(
                stringResource(if (paused) R.string.action_resume else R.string.action_pause),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onDone,
            enabled = enabled,
            shape = MaterialTheme.shapes.large,
            colors = listeningButtonColors(colors.listeningAction, colors.onListeningAction),
            modifier = Modifier
                .weight(1.6f)
                .height(76.dp),
        ) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.action_done), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun listeningButtonColors(container: Color, content: Color) = ButtonDefaults.buttonColors(
    containerColor = container,
    contentColor = content,
    disabledContainerColor = container,
    disabledContentColor = content.copy(alpha = 0.6f),
)
