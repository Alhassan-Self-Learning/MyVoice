package com.myvoice.app.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.ui.components.ColorDot
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.TimeDialog
import com.myvoice.app.ui.components.dueText
import com.myvoice.app.ui.components.itemLabel
import com.myvoice.app.ui.sections.LocalSections
import com.myvoice.app.ui.sections.NewSectionDialog
import com.myvoice.app.ui.theme.swatch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Everything about a note but its words: the colour, the section, the kind and the time. Each choice counts at once.
 *
 * @param canDelete false when the note is all there is, because then the screen itself offers to delete it.
 */
@Composable
fun NoteControls(item: ItemEntity, viewModel: DumpDetailViewModel, canDelete: Boolean, modifier: Modifier = Modifier) {
    // Comes back when the owner picks another kind and then a task again.
    var lastDue by rememberSaveable(item.id) { mutableStateOf(item.dueAt) }
    var asking by rememberSaveable(item.id) { mutableStateOf<Question?>(null) }
    fun setDue(dueAt: Long?) {
        lastDue = dueAt
        viewModel.setDue(item.id, dueAt)
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choices(R.string.note_color) {
            Dot(null, selected = item.color == null) { viewModel.setColor(item.id, null) }
            NoteColor.entries.forEach {
                Dot(it, selected = item.color == it) { viewModel.setColor(item.id, it) }
            }
        }
        Choices(R.string.section_label) {
            FilterOption(stringResource(R.string.section_none), item.sectionId == null) { viewModel.setSection(item.id, null) }
            LocalSections.current.forEach {
                FilterOption(it.name, item.sectionId == it.id) { viewModel.setSection(item.id, it.id) }
            }
            IconButton(onClick = { asking = Question.SECTION_NAME }) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.section_new),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Choices(R.string.note_kind) {
            ItemKind.entries.forEach {
                FilterOption(stringResource(it.itemLabel), item.kind == it) { viewModel.setKind(item.id, it, lastDue) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (item.kind == ItemKind.TASK) {
                val due = item.dueAt
                Action(if (due == null) stringResource(R.string.edit_add_time) else dueText(due)) { asking = Question.TIME }
                if (due != null) Action(stringResource(R.string.edit_remove_time)) { setDue(null) }
            }
            Action(stringResource(if (item.pinned) R.string.edit_unpin else R.string.edit_pin)) {
                viewModel.setPinned(item.id, !item.pinned)
            }
            if (canDelete) {
                TextButton(onClick = { asking = Question.DELETE }, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.edit_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    val close = { asking = null }
    when (asking) {
        null -> Unit
        Question.TIME -> DuePicker(
            initial = item.dueAt,
            onPicked = {
                setDue(it)
                close()
            },
            onDismiss = close,
        )
        Question.SECTION_NAME -> NewSectionDialog(
            onSave = {
                viewModel.putInNewSection(item.id, it)
                close()
            },
            onDismiss = close,
        )
        Question.DELETE -> AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.edit_delete_title)) },
            text = { Text(stringResource(R.string.edit_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        close()
                        viewModel.deleteItem(item.id)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

private enum class Question { TIME, SECTION_NAME, DELETE }

@Composable
private fun Choices(title: Int, options: @Composable () -> Unit) {
    Column {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { options() }
    }
}

/** One colour to choose, or none. */
@Composable
private fun Dot(color: NoteColor?, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(color?.label ?: R.string.note_color_none)
    ColorDot(
        color = color?.swatch ?: MaterialTheme.colorScheme.surface,
        selected = selected,
        modifier = Modifier
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(vertical = 4.dp),
    )
}

private val NoteColor.label: Int
    get() = when (this) {
        NoteColor.ROSE -> R.string.note_color_rose
        NoteColor.YELLOW -> R.string.note_color_yellow
        NoteColor.GREEN -> R.string.note_color_green
        NoteColor.TEAL -> R.string.note_color_teal
        NoteColor.BLUE -> R.string.note_color_blue
        NoteColor.VIOLET -> R.string.note_color_violet
    }

@Composable
private fun Action(label: String, onClick: () -> Unit) =
    TextButton(onClick, contentPadding = PaddingValues(0.dp)) { Text(label) }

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
