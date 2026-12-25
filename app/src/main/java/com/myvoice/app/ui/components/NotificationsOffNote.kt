package com.myvoice.app.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.myvoice.app.R
import com.myvoice.app.reminder.canNotify

/** Says that no reminder can appear and leads to the switch. Shows nothing while notifications are allowed. */
@Composable
fun NotificationsOffNote(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(context.canNotify()) }
    LifecycleResumeEffect(context) {
        allowed = context.canNotify()
        onPauseOrDispose {}
    }
    if (allowed) return
    Column(modifier) {
        Text(
            stringResource(R.string.reminder_blocked),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(end = 16.dp),
        )
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
            contentPadding = PaddingValues(0.dp),
        ) { Text(stringResource(R.string.reminder_allow)) }
    }
}
