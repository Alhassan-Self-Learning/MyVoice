package com.myvoice.app.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.R
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.voice.OfflineLanguage
import com.myvoice.app.voice.SpeechLanguage
import kotlinx.coroutines.launch

/** The spoken language, and which languages work without a connection. */
@Composable
fun SpeechSettingsSection() {
    val container = (LocalContext.current.applicationContext as MyVoiceApplication).container
    val language by container.speechSettings.language.collectAsStateWithLifecycle()

    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(
            stringResource(R.string.settings_speech),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.settings_speech_language),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row {
            SpeechLanguage.entries.forEach {
                FilterOption(it.ownName, selected = it == language) { container.speechSettings.setLanguage(it) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) OfflineLanguages()
    }
}

@Composable
private fun OfflineLanguages() {
    val engine = (LocalContext.current.applicationContext as MyVoiceApplication).container.speechEngine
    val scope = rememberCoroutineScope()
    var languages by remember { mutableStateOf<Map<SpeechLanguage, OfflineLanguage>?>(null) }
    LaunchedEffect(Unit) { languages = engine.offlineLanguages() }

    // Nothing is shown when the phone can't tell.
    val known = languages ?: return
    Text(
        stringResource(R.string.settings_speech_offline),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
    known.forEach { (language, status) ->
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(language.ownName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (status == OfflineLanguage.AVAILABLE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(
                    onClick = {
                        languages = known + (language to OfflineLanguage.DOWNLOADING)
                        scope.launch {
                            engine.download(language)
                            languages = engine.offlineLanguages()
                        }
                    },
                ) { Text(stringResource(R.string.settings_speech_download)) }
            } else {
                Text(
                    stringResource(
                        when (status) {
                            OfflineLanguage.READY -> R.string.settings_speech_ready
                            OfflineLanguage.UNSUPPORTED -> R.string.settings_speech_unsupported
                            else -> R.string.settings_speech_downloading
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
