package com.myvoice.app.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity

@Composable
fun dueText(dueAt: Long): String {
    val context = LocalContext.current
    return if (DateUtils.isToday(dueAt)) {
        stringResource(R.string.due_today, DateUtils.formatDateTime(context, dueAt, DateUtils.FORMAT_SHOW_TIME))
    } else {
        fullDueText(context, dueAt)
    }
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
