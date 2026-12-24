package com.myvoice.app.ui.detail

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.myvoice.app.ui.components.BackButton
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.rememberCopyAllAction

@Composable
fun DumpDetailScreen(viewModel: DumpDetailViewModel, onBack: () -> Unit) {
    val dump by viewModel.dump.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp)) {
            BackButton(onBack)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { confirmDelete = true }) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete),
                )
            }
        }
        dump?.let {
            DumpContent(it, onDoneChange = viewModel::setDone, modifier = Modifier.weight(1f))
            CopyAllButton(it)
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
private fun CopyAllButton(dump: DumpWithItems) {
    Button(
        onClick = rememberCopyAllAction(dump),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
            .heightIn(min = 76.dp),
    ) {
        Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.action_copy_all), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun DumpContent(dump: DumpWithItems, onDoneChange: (Long, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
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
            ItemRow(item = item, onDoneChange = { onDoneChange(item.id, it) })
        }
        item(key = "transcript") {
            LineRow(LineMark.TALK, trailing = { CopyButton(dump.dump.transcript) }) {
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
