package com.myvoice.app.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.reminder.ReminderSettings
import com.myvoice.app.shortcut.PhoneMaker
import com.myvoice.app.shortcut.openAppDetails
import com.myvoice.app.shortcut.openXiaomiAutostart
import com.myvoice.app.ui.components.NotificationsOffNote
import com.myvoice.app.ui.components.TimeDialog
import java.time.LocalTime
import java.util.Calendar

/** Reminders for tasks are always on. The daily review is the owner's choice. */
@Composable
fun ReminderSettingsSection(settings: ReminderSettings) {
    val context = LocalContext.current
    val review by settings.review.collectAsStateWithLifecycle()
    var pickingTime by rememberSaveable { mutableStateOf(false) }

    SettingRow(stringResource(R.string.settings_reminders), stringResource(R.string.settings_reminders_body))
    NotificationsOffNote(Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    SettingSwitch(stringResource(R.string.settings_review), review.enabled) { settings.setReview(review.copy(enabled = it)) }
    if (review.enabled) {
        val time = DateFormat.getTimeFormat(context).format(review.time.toDate())
        SettingButton(stringResource(R.string.settings_review_time, time)) { pickingTime = true }
    } else {
        SettingNote(stringResource(R.string.settings_review_body))
    }
    when (PhoneMaker.current) {
        PhoneMaker.XIAOMI -> {
            SettingNote(stringResource(R.string.settings_reminders_xiaomi))
            SettingButton(stringResource(R.string.settings_reminders_xiaomi_open)) { context.openXiaomiAutostart() }
        }
        PhoneMaker.SAMSUNG -> {
            SettingNote(stringResource(R.string.settings_reminders_samsung))
            SettingButton(stringResource(R.string.settings_reminders_samsung_open)) { context.openAppDetails() }
        }
        PhoneMaker.OTHER -> Unit
    }
    if (pickingTime) {
        TimeDialog(
            initial = review.time,
            onPicked = {
                settings.setReview(review.copy(time = it))
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
    }
}

private fun LocalTime.toDate() = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
}.time
