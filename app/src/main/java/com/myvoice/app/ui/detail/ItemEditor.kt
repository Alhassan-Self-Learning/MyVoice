package com.myvoice.app.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.TimeDialog
import com.myvoice.app.ui.components.dueText
import com.myvoice.app.ui.components.itemLabel
import com.myvoice.app.ui.sections.LocalSections
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Lets the owner correct what sorting got wrong: the words, the kind, the time and the section. */
@Composable
fun ItemEditor(
    item: ItemEntity,
    onSave: (kind: ItemKind, text: String, dueAt: Long?, sectionId: Long?) -> Unit,
    onPinnedChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Not the value-based field: in a dialog on a tall screen that one never stops redrawing.
    val text = rememberTextFieldState(item.text)
    var kind by rememberSaveable(item.id) { mutableStateOf(item.kind) }
    var dueAt by rememberSaveable(item.id) { mutableStateOf(item.dueAt) }
    var sectionId by rememberSaveable(item.id) { mutableStateOf(item.sectionId) }
    var pickingTime by rememberSaveable(item.id) { mutableStateOf(false) }

    if (pickingTime) {
        DuePicker(
            initial = dueAt,
            onPicked = {
                dueAt = it
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    state = text,
                    label = { Text(stringResource(R.string.edit_text)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow {
                    ItemKind.entries.forEach {
                        FilterOption(stringResource(it.itemLabel), selected = kind == it, inDialog = true) { kind = it }
                    }
                }
                if (kind == ItemKind.TASK) {
                    val due = dueAt
                    TextButton(onClick = { pickingTime = true }) {
                        Text(if (due == null) stringResource(R.string.edit_add_time) else dueText(due))
                    }
                    if (due != null) {
                        TextButton(onClick = { dueAt = null }) { Text(stringResource(R.string.edit_remove_time)) }
                    }
                }
                val sections = LocalSections.current
                if (sections.isNotEmpty()) {
                    Text(
                        stringResource(R.string.section_label),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    FlowRow {
                        FilterOption(stringResource(R.string.section_none), sectionId == null, inDialog = true) {
                            sectionId = null
                        }
                        sections.forEach {
                            FilterOption(it.name, sectionId == it.id, inDialog = true) { sectionId = it.id }
                        }
                    }
                }
                TextButton(onClick = { onPinnedChange(!item.pinned) }) {
                    Text(stringResource(if (item.pinned) R.string.edit_unpin else R.string.edit_pin))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.edit_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(kind, text.text.toString(), dueAt, sectionId) }, enabled = text.text.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Asks for the day first and the time second. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DuePicker(initial: Long?, onPicked: (Long) -> Unit, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val start = initial?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
        ?: LocalDate.now(zone).plusDays(1).atTime(LocalTime.of(9, 0))
    // The date picker counts days in UTC, whatever the phone's zone is.
    val date = rememberDatePickerState(start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    var dayPicked by rememberSaveable { mutableStateOf(false) }

    if (!dayPicked) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = { dayPicked = true }, enabled = date.selectedDateMillis != null) {
                    Text(stringResource(R.string.action_next))
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(date, Modifier.verticalScroll(rememberScrollState())) }
        return
    }
    TimeDialog(
        initial = start.toLocalTime(),
        onPicked = { time ->
            date.selectedDateMillis?.let { millis ->
                val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                onPicked(day.atTime(time).atZone(zone).toInstant().toEpochMilli())
            }
        },
        onDismiss = onDismiss,
    )
}
