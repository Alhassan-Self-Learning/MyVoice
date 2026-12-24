package com.myvoice.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.BuildConfig
import com.myvoice.app.R
import com.myvoice.app.ai.AiState
import com.myvoice.app.ui.components.ScreenHeader
import com.myvoice.app.ui.components.message

private const val KEY_PAGE = "https://aistudio.google.com/apikey"

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, shortcutSection: @Composable () -> Unit = {}) {
    val ai by viewModel.ai.collectAsStateWithLifecycle()
    val keyEntry by viewModel.keyEntry.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(stringResource(R.string.nav_settings), onBack)
        shortcutSection()
        SettingRow(
            title = stringResource(R.string.settings_organizer),
            value = stringResource(
                if (ai.active) R.string.settings_organizer_gemini else R.string.settings_organizer_on_device,
            ),
        )
        if (ai.hasKey) {
            SavedKey(ai, viewModel::setEnabled, viewModel::removeKey)
        } else {
            KeyEntry(keyEntry, viewModel::saveKey)
        }
        keyEntry.message?.let { SettingNote(stringResource(it), MaterialTheme.colorScheme.error) }
        SettingNote(stringResource(R.string.settings_ai_privacy))
        SpeechSettingsSection()
        SettingRow(
            title = stringResource(R.string.settings_version),
            value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
    }
}

@Composable
private fun SavedKey(ai: AiState, onEnabledChange: (Boolean) -> Unit, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = ai.enabled, role = Role.Switch, onValueChange = onEnabledChange)
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(
            stringResource(R.string.settings_ai_switch),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = ai.enabled, onCheckedChange = null)
    }
    ai.problem?.let {
        SettingNote(
            stringResource(R.string.settings_ai_last_problem, stringResource(it.message)),
            MaterialTheme.colorScheme.error,
        )
    }
    SettingNote(stringResource(R.string.settings_ai_key_saved, ai.keyEnding.orEmpty()))
    TextButton(onClick = onRemove, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(stringResource(R.string.settings_ai_remove_key))
    }
}

@Composable
private fun KeyEntry(state: KeyEntryState, onSave: (String) -> Unit) {
    // Not saveable on purpose: saved screen state would hold the key unencrypted.
    var key by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    SettingNote(stringResource(R.string.settings_ai_intro))
    TextButton(onClick = { uriHandler.openUri(KEY_PAGE) }, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(stringResource(R.string.settings_ai_get_key))
    }
    OutlinedTextField(
        value = key,
        onValueChange = { key = it },
        label = { Text(stringResource(R.string.settings_ai_key)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        // A password keyboard does not learn or suggest what is typed.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
    )
    Button(
        onClick = { onSave(key) },
        enabled = key.isNotBlank() && !state.checking,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(stringResource(if (state.checking) R.string.settings_ai_checking else R.string.settings_ai_save_key))
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingNote(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
    )
}
