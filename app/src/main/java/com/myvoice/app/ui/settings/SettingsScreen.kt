package com.myvoice.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.BuildConfig
import com.myvoice.app.R
import com.myvoice.app.ai.AiState
import com.myvoice.app.ui.components.OutlinedGroup
import com.myvoice.app.ui.components.ScreenHeader
import com.myvoice.app.ui.components.message

private const val KEY_PAGE = "https://aistudio.google.com/apikey"

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    firstSections: @Composable () -> Unit = {},
    moreSections: @Composable () -> Unit = {},
) {
    val ai by viewModel.ai.collectAsStateWithLifecycle()
    val keyEntry by viewModel.keyEntry.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(stringResource(R.string.nav_settings), onBack)
        firstSections()
        OutlinedGroup {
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
        }
        OutlinedGroup { SpeechSettingsSection() }
        moreSections()
        OutlinedGroup {
            SettingRow(
                title = stringResource(R.string.settings_version),
                value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            )
        }
    }
}

@Composable
private fun SavedKey(ai: AiState, onEnabledChange: (Boolean) -> Unit, onRemove: () -> Unit) {
    SettingSwitch(stringResource(R.string.settings_ai_switch), ai.enabled, onEnabledChange)
    ai.problem?.let {
        SettingNote(
            stringResource(R.string.settings_ai_last_problem, stringResource(it.message)),
            MaterialTheme.colorScheme.error,
        )
    }
    SettingNote(stringResource(R.string.settings_ai_key_saved, ai.keyEnding.orEmpty()))
    SettingButton(stringResource(R.string.settings_ai_remove_key), onClick = onRemove)
}

@Composable
private fun KeyEntry(state: KeyEntryState, onSave: (String) -> Unit) {
    // Not saveable on purpose: saved screen state would hold the key unencrypted.
    var key by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    SettingNote(stringResource(R.string.settings_ai_intro))
    SettingButton(stringResource(R.string.settings_ai_get_key)) { uriHandler.openUri(KEY_PAGE) }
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
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
    Button(
        onClick = { onSave(key) },
        enabled = key.isNotBlank() && !state.checking,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(stringResource(if (state.checking) R.string.settings_ai_checking else R.string.settings_ai_save_key))
    }
}
