package com.myvoice.app.ui.detail

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.ui.components.BackButton
import com.myvoice.app.ui.components.BigCopyButton
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.NotificationsOffNote
import com.myvoice.app.ui.components.RowOutline
import com.myvoice.app.ui.components.message
import com.myvoice.app.ui.components.rememberCopyAllAction
import com.myvoice.app.ui.components.share
import com.myvoice.app.ui.components.shareText
import com.myvoice.app.ui.navigation.Motion

/** @param openItemId the note to open, when the dump has more than one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DumpDetailScreen(viewModel: DumpDetailViewModel, onBack: () -> Unit, openItemId: Long? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
            BackButton(onBack)
            Spacer(Modifier.weight(1f))
            state?.dump?.takeIf { it.dump.transcript.isNotEmpty() }?.let { dump ->
                IconButton(onClick = { context.share(dump.shareText(context)) }) {
                    Icon(painterResource(R.drawable.ic_share), stringResource(R.string.action_share))
                }
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete),
                )
            }
        }
        state?.let {
            DumpContent(it, viewModel, openItemId, Modifier.weight(1f))
            // A recording has nothing to copy until it is turned into text. While writing, the keyboard needs the space.
            if (it.dump.dump.transcript.isNotEmpty() && !WindowInsets.isImeVisible) {
                BigCopyButton(stringResource(R.string.action_copy_all), onClick = rememberCopyAllAction(it.dump))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.detail_delete_title)) },
            text = { Text(stringResource(R.string.detail_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete(onDeleted = onBack)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DumpContent(state: DumpDetailState, viewModel: DumpDetailViewModel, openItemId: Long?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dump = state.dump
    val notes = dump.items.sortedBy { it.position }
    var openedId by rememberSaveable { mutableStateOf(openItemId) }
    // The row above the notes is the time.
    val list = rememberLazyListState(notes.indexOfFirst { it.id == openItemId }.let { if (it > 0) it + 1 else 0 })
    LazyColumn(modifier, list) {
        item(key = "time") {
            LineRow(LineMark.START, startsLine = true, firstLine = MaterialTheme.typography.headlineLarge) {
                Text(
                    text = DateUtils.formatDateTime(context, dump.dump.createdAt, DateUtils.FORMAT_SHOW_TIME),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = DateUtils.formatDateTime(
                        context,
                        dump.dump.createdAt,
                        DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (dump.dump.status == DumpStatus.FAILED) {
            item(key = "failed") {
                LineRow(LineMark.NONE) {
                    Text(
                        stringResource(R.string.detail_failed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
            }
        }
        items(notes, key = { it.id }) { note ->
            Note(
                note = note,
                tags = dump.tagsOf(note),
                viewModel = viewModel,
                // Sorting replaces the items, which would throw an edit in progress away.
                isOpen = !state.sorting && (notes.size == 1 || note.id == openedId),
                isOnly = notes.size == 1,
                onOpen = if (state.sorting) null else ({ openedId = note.id }),
            )
        }
        // Until the words are sorted they are the note.
        if (notes.isEmpty() && dump.dump.transcript.isNotEmpty()) {
            item(key = "words") {
                LineRow(
                    mark = LineMark.TALK,
                    modifier = if (state.sorting) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = stringResource(R.string.edit_title), onClick = viewModel::keepAsNote)
                    },
                    outline = RowOutline.WHOLE,
                    trailing = { CopyButton(dump.dump.transcript) },
                ) { Text(dump.dump.transcript, style = MaterialTheme.typography.bodyLarge) }
            }
        }
        val now = System.currentTimeMillis()
        if (notes.any { it.completedAt == null && (it.dueAt ?: 0) > now }) {
            item(key = "reminders") { NotificationsOffNote(Modifier.padding(start = 64.dp)) }
        }
        if (dump.dump.transcript.isNotEmpty() && (state.sorting || state.canSortWithAi)) {
            item(key = "sorting") { SortingRow(state, viewModel::sortWithAi) }
        }
        if (dump.dump.audioFile != null) {
            item(key = "recording") { RecordingSection(dump.dump) }
        }
    }
}

/** One note. When it is open its words can be changed in place, and everything else about it is below them. */
@Composable
private fun Note(
    note: ItemEntity,
    tags: List<String>,
    viewModel: DumpDetailViewModel,
    isOpen: Boolean,
    isOnly: Boolean,
    onOpen: (() -> Unit)?,
) {
    val field = if (isOpen) rememberTextFieldState(note.text) else null
    if (field != null) {
        LaunchedEffect(field) {
            snapshotFlow { field.text.toString() }.collect { viewModel.saveText(note.id, it) }
        }
    }
    Column {
        ItemRow(
            item = note,
            onDoneChange = { viewModel.setDone(note.id, it) },
            tags = tags,
            field = field,
            onClickLabel = stringResource(R.string.edit_title),
            onClick = onOpen.takeIf { !isOpen },
        )
        AnimatedVisibility(isOpen, enter = Motion.unfold, exit = Motion.fold) {
            LineRow(LineMark.NONE) {
                NoteControls(note, viewModel, canDelete = !isOnly, modifier = Modifier.padding(end = 8.dp))
            }
        }
    }
}

/** Says that sorting is going on, or offers to do it again and says why it went wrong. */
@Composable
private fun SortingRow(state: DumpDetailState, onSort: () -> Unit) {
    LineRow(LineMark.NONE) {
        if (state.sorting) {
            Text(
                stringResource(R.string.detail_sorting),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@LineRow
        }
        state.problem?.let {
            Text(
                stringResource(it.message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
        val sortedByAi = state.dump.dump.organizedBy !in listOf(null, OnDeviceOrganizer.ID)
        TextButton(onClick = onSort, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(if (sortedByAi) R.string.detail_sort_again else R.string.detail_sort_with_gemini))
        }
    }
}
