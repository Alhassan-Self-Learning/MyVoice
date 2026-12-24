package com.myvoice.app.ui.shortcut

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.shortcut.AssistantShortcut
import com.myvoice.app.shortcut.ShortcutPrompt

/** Offers the power button until it is set up or declined, and speaks up again if the phone takes it away. */
@Composable
fun ShortcutPromptRow(shortcut: AssistantShortcut, onSetUp: () -> Unit) {
    val state by shortcut.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(shortcut) {
        shortcut.refresh()
        onPauseOrDispose {}
    }
    val message = when (state.prompt) {
        ShortcutPrompt.NONE -> return
        ShortcutPrompt.SET_UP -> R.string.shortcut_prompt_set_up
        ShortcutPrompt.LOST -> R.string.shortcut_prompt_lost
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            stringResource(message),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Row {
            TextButton(onClick = onSetUp) { Text(stringResource(R.string.shortcut_prompt_open)) }
            TextButton(onClick = shortcut::hidePrompt) {
                Text(
                    stringResource(R.string.shortcut_prompt_hide),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The row in Settings that leads to the setup guide. */
@Composable
fun ShortcutSetting(shortcut: AssistantShortcut, onOpen: () -> Unit) {
    val state by shortcut.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(shortcut) {
        shortcut.refresh()
        onPauseOrDispose {}
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(stringResource(R.string.settings_shortcut), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(if (state.isAssistant) R.string.settings_shortcut_on else R.string.settings_shortcut_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
