package com.myvoice.app.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.myvoice.app.R
import com.myvoice.app.data.local.SectionEntity

/** The owner's sections in the order of their tabs, for every screen that shows items. */
val LocalSections = compositionLocalOf { emptyList<SectionEntity>() }

private const val MAX_NAME = 30

@Composable
fun NewSectionDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) =
    NameDialog(stringResource(R.string.section_new), initial = "", taken = LocalSections.current, onSave, onDismiss) {
        Text(
            stringResource(R.string.section_new_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

/** Renames, moves or deletes a section. */
@Composable
fun SectionEditor(
    section: SectionEntity,
    onRename: (String) -> Unit,
    onMoveToFront: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sections = LocalSections.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.section_delete_title, section.name)) },
            text = { Text(stringResource(R.string.section_delete_body)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }
    NameDialog(stringResource(R.string.section_edit), section.name, sections - section, onRename, onDismiss) {
        if (section != sections.firstOrNull()) {
            TextButton(onClick = onMoveToFront) { Text(stringResource(R.string.section_to_front)) }
        }
        TextButton(onClick = { confirmDelete = true }) {
            Text(stringResource(R.string.section_delete), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    taken: List<SectionEntity>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    more: @Composable ColumnScope.() -> Unit,
) {
    val name = rememberTextFieldState(initial)
    val entered = name.text.trim().toString()
    val isTaken = taken.any { it.name.equals(entered, ignoreCase = true) }
    val focus = remember { FocusRequester() }
    if (initial.isEmpty()) LaunchedEffect(focus) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    state = name,
                    label = { Text(stringResource(R.string.section_name)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLengthTrim(MAX_NAME),
                    isError = isTaken,
                    supportingText = if (isTaken) ({ Text(stringResource(R.string.section_taken)) }) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
                more()
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(entered) }, enabled = entered.isNotEmpty() && !isTaken) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Asks which section an item goes in. */
@Composable
fun SectionPicker(current: Long?, onPick: (Long?) -> Unit, onPickNew: (String) -> Unit, onDismiss: () -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        NewSectionDialog(onSave = onPickNew, onDismiss = onDismiss)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.section_pick)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LocalSections.current.forEach { section ->
                    Choice(section.name, selected = section.id == current) { onPick(section.id) }
                }
                if (current != null) Choice(stringResource(R.string.section_none), selected = false) { onPick(null) }
                TextButton(onClick = { adding = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(stringResource(R.string.section_new))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
