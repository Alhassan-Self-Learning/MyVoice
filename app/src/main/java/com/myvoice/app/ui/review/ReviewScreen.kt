package com.myvoice.app.ui.review

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.ui.components.BigCopyButton
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.ScreenHeader
import com.myvoice.app.ui.components.rememberCopyAction
import com.myvoice.app.ui.components.shareText

@Composable
fun ReviewScreen(viewModel: ReviewViewModel, onBack: () -> Unit, onOpenDump: (Long) -> Unit) {
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val state = loaded
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.review_title), onBack)
        if (state == null) return@Column
        Text(
            pluralStringResource(R.plurals.review_done, state.doneToday, state.doneToday),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp)) {
            val tasks: @Composable (ItemEntity, Modifier) -> Unit = { task, modifier ->
                ItemRow(
                    item = task,
                    onDoneChange = { viewModel.setDone(task.id, it) },
                    onClick = { onOpenDump(task.dumpId) },
                    action = {
                        TextButton(
                            onClick = { viewModel.moveToTomorrow(task) },
                            contentPadding = PaddingValues(0.dp),
                        ) { Text(stringResource(R.string.review_tomorrow)) }
                    },
                    modifier = modifier,
                )
            }
            val thoughts: @Composable (ItemEntity, Modifier) -> Unit = { item, modifier ->
                ItemRow(item, onDoneChange = {}, onClick = { onOpenDump(item.dumpId) }, modifier = modifier)
            }
            val sections = listOf(
                Section(R.string.review_due, state.due, tasks),
                Section(R.string.review_undated, state.undated, tasks),
                Section(R.string.review_thoughts, state.thoughts, thoughts),
            ).filter { it.items.isNotEmpty() }
            if (sections.isEmpty()) {
                item(key = "empty") {
                    LineRow(LineMark.TALK, startsLine = true, firstLine = MaterialTheme.typography.headlineSmall) {
                        Text(stringResource(R.string.review_empty), style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            sections.forEachIndexed { index, section -> section(section, startsLine = index == 0) }
        }
        if (state.caught.isNotEmpty()) {
            val copy = rememberCopyAction()
            val context = LocalContext.current
            BigCopyButton(stringResource(R.string.review_copy)) { copy(state.caught.shareText(context)) }
        }
    }
}

private class Section(
    val title: Int,
    val items: List<ItemEntity>,
    val row: @Composable (ItemEntity, Modifier) -> Unit,
)

private fun LazyListScope.section(section: Section, startsLine: Boolean) {
    item(key = "title-${section.title}") {
        LineRow(LineMark.START, Modifier.animateItem(), startsLine, firstLine = MaterialTheme.typography.titleLarge) {
            Text(
                stringResource(section.title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    items(section.items, key = { it.id }) { section.row(it, Modifier.animateItem()) }
}
