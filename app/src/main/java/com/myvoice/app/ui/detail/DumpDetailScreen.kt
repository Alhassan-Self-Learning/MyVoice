package com.myvoice.app.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.domain.DumpStatus
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.components.BackButton
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.ItemCard
import com.myvoice.app.ui.components.label

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DumpDetailScreen(viewModel: DumpDetailViewModel, onBack: () -> Unit) {
    val dump by viewModel.dump.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.detail_title)) },
            navigationIcon = { BackButton(onBack) },
            actions = {
                dump?.let { CopyAllButton(it) }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.action_delete),
                    )
                }
            },
        )
        dump?.let { DumpContent(it, onDoneChange = viewModel::setDone) }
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
    val names = ItemKind.entries.associateWith { stringResource(it.label) }
    CopyButton(
        text = dump.toShareText { names.getValue(it) },
        label = stringResource(R.string.action_copy_all),
    )
}

@Composable
private fun DumpContent(dump: DumpWithItems, onDoneChange: (Long, Boolean) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (dump.dump.status == DumpStatus.FAILED) {
            item(key = "failed") {
                Text(stringResource(R.string.detail_failed), color = MaterialTheme.colorScheme.error)
            }
        }
        items(dump.items.sortedBy { it.position }, key = { it.id }) { item ->
            ItemCard(item = item, onDoneChange = { onDoneChange(item.id, it) })
        }
        item(key = "transcript") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.detail_transcript),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp),
                )
                CopyButton(dump.dump.transcript)
            }
            SelectionContainer {
                Text(dump.dump.transcript, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
