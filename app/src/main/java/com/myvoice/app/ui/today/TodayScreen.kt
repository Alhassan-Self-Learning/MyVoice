package com.myvoice.app.ui.today

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.ItemCard

@Composable
fun TodayScreen(viewModel: TodayViewModel, onOpenDump: (Long) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when {
        state.loading -> Unit
        state.recentDumps.isEmpty() -> EmptyToday()
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // The bottom space keeps the last card clear of the New dump button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.openTasks.isNotEmpty()) {
                item(key = "tasks-header") { SectionHeader(R.string.today_open_tasks) }
                items(state.openTasks, key = { "task-${it.id}" }) { task ->
                    ItemCard(
                        item = task,
                        onDoneChange = { viewModel.setDone(task.id, it) },
                        onClick = { onOpenDump(task.dumpId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            item(key = "recent-header") { SectionHeader(R.string.today_recent) }
            items(state.recentDumps, key = { "dump-${it.dump.id}" }) { dump ->
                DumpCard(dump, onClick = { onOpenDump(dump.dump.id) }, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun SectionHeader(title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun DumpCard(dump: DumpWithItems, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
            ) {
                Text(
                    text = dump.dump.title ?: dump.dump.transcript,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DateUtils.getRelativeTimeSpanString(dump.dump.createdAt).toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CopyButton(dump.dump.transcript)
        }
    }
}

@Composable
private fun EmptyToday() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.today_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.today_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
