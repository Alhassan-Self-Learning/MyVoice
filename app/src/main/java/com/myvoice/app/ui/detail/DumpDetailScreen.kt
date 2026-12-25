package com.myvoice.app.ui.detail

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

@Composable
fun DumpDetailScreen(viewModel: DumpDetailViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editedItemId by rememberSaveable { mutableStateOf<Long?>(null) }

    Column(Modifier.fillMaxSize()) {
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
            DumpContent(
                state = it,
                onDoneChange = viewModel::setDone,
                onEdit = { item -> editedItemId = item },
                onSort = viewModel::sortWithAi,
                modifier = Modifier.weight(1f),
            )
            // A recording has nothing to copy until it is turned into text.
            if (it.dump.dump.transcript.isNotEmpty()) {
                BigCopyButton(stringResource(R.string.action_copy_all), onClick = rememberCopyAllAction(it.dump))
            }
        }
    }

    state?.dump?.items?.find { it.id == editedItemId }?.let { item ->
        ItemEditor(
            item = item,
            onSave = { kind, text, dueAt, sectionId ->
                viewModel.editItem(item.id, kind, text, dueAt, sectionId)
                editedItemId = null
            },
            onPinnedChange = { viewModel.setPinned(item.id, it) },
            onDelete = {
                viewModel.deleteItem(item.id)
                editedItemId = null
            },
            onDismiss = { editedItemId = null },
        )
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
private fun DumpContent(
    state: DumpDetailState,
    onDoneChange: (Long, Boolean) -> Unit,
    onEdit: (Long) -> Unit,
    onSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dump = state.dump
    LazyColumn(modifier) {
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
        dump.dump.summary?.let { summary ->
            item(key = "summary") {
                LineRow(LineMark.NONE, outline = RowOutline.WHOLE, trailing = { CopyButton(summary) }) {
                    Text(summary, style = MaterialTheme.typography.bodyLarge)
                }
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
        items(dump.items.sortedBy { it.position }, key = { it.id }) { item ->
            ItemRow(
                item = item,
                onDoneChange = { onDoneChange(item.id, it) },
                tags = dump.tagsOf(item),
                onClickLabel = stringResource(R.string.edit_title),
                // Sorting replaces the items, which would throw an edit in progress away.
                onClick = if (state.sorting) null else ({ onEdit(item.id) }),
            )
        }
        val now = System.currentTimeMillis()
        if (dump.items.any { it.completedAt == null && (it.dueAt ?: 0) > now }) {
            item(key = "reminders") { NotificationsOffNote(Modifier.padding(start = 64.dp)) }
        }
        if (dump.dump.transcript.isNotEmpty() && (state.sorting || state.canSortWithAi)) {
            item(key = "sorting") { SortingRow(state, onSort) }
        }
        if (dump.dump.audioFile != null) {
            item(key = "recording") { RecordingSection(dump.dump) }
        }
        if (dump.dump.transcript.isEmpty()) return@LazyColumn
        item(key = "transcript") {
            LineRow(LineMark.TALK, outline = RowOutline.WHOLE, trailing = { CopyButton(dump.dump.transcript) }) {
                Text(
                    stringResource(R.string.detail_transcript),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                SelectionContainer {
                    Text(dump.dump.transcript, style = MaterialTheme.typography.bodyLarge)
                }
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
