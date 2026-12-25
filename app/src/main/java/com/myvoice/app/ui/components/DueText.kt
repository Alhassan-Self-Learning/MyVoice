package com.myvoice.app.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun dueText(dueAt: Long): String {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val nearDay = when (Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDate()) {
        today -> R.string.due_today
        today.plusDays(1) -> R.string.due_tomorrow
        else -> return fullDueText(context, dueAt)
    }
    return stringResource(nearDay, DateUtils.formatDateTime(context, dueAt, DateUtils.FORMAT_SHOW_TIME))
}

/** Always names the day, so that it stays right when it is pasted somewhere and read later. */
fun fullDueText(context: Context, dueAt: Long): String = DateUtils.formatDateTime(
    context,
    dueAt,
    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
        DateUtils.FORMAT_ABBREV_ALL,
)

/** What copying an item gives: its text, and its time when it has one. */
fun ItemEntity.copyText(dueName: (Long) -> String): String = dueAt?.let { "$text (${dueName(it)})" } ?: text
