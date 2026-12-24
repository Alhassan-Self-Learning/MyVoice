package com.myvoice.app.ui.capture

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.myvoice.app.R
import com.myvoice.app.ui.components.BackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypingScreen(
    saving: Boolean,
    microphoneDenied: Boolean,
    onSave: (String) -> Unit,
    onSpeak: () -> Unit,
    onBack: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (!microphoneDenied) focus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.capture_title)) },
            navigationIcon = { BackButton(onBack) },
            actions = {
                if (text.isBlank() && !microphoneDenied) {
                    IconButton(onClick = onSpeak) {
                        Icon(painterResource(R.drawable.ic_wave), stringResource(R.string.action_speak))
                    }
                }
            },
        )
        if (microphoneDenied) MicrophoneDenied(onSpeak)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.capture_hint)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .focusRequester(focus),
        )
        Button(
            onClick = { onSave(text) },
            enabled = text.isNotBlank() && !saving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

@Composable
private fun MicrophoneDenied(onAskAgain: () -> Unit) {
    val activity = LocalActivity.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            stringResource(R.string.microphone_denied),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        TextButton(
            onClick = {
                val canAsk = activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) ?: true
                if (canAsk) {
                    onAskAgain()
                } else {
                    // Android no longer shows its question after two refusals, only the settings can change it.
                    activity.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${activity.packageName}".toUri()),
                    )
                }
            },
        ) { Text(stringResource(R.string.action_allow_microphone)) }
    }
}
