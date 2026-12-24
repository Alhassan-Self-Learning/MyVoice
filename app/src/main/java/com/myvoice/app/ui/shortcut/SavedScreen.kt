package com.myvoice.app.ui.shortcut

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.myvoice.app.R
import com.myvoice.app.ui.theme.voice

/** Shown over the lock screen after a dump. It never shows the words, because anyone could be looking. */
@Composable
fun SavedScreen(onOpen: () -> Unit) {
    val colors = MaterialTheme.voice
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(R.string.saved_title),
                style = MaterialTheme.typography.displaySmall,
                color = colors.onListening,
            )
            Text(
                stringResource(R.string.saved_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onListening,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
            )
        }
        Button(
            onClick = onOpen,
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.listeningAction,
                contentColor = colors.onListeningAction,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.saved_open))
        }
    }
}
