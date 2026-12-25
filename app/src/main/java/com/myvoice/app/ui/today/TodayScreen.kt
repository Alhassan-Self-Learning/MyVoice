package com.myvoice.app.ui.today

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.myvoice.app.ui.components.CaptureBar
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.rememberCopyAllAction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Everything caught lately on one voice line, oldest at the top, running down into the capture bar. */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onOpenDump: (Long) -> Unit,
    onCapture: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onReview: () -> Unit,
    prompt: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var openTasksOnly by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TodayHeader(onOpenLibrary, onOpenSettings)
        prompt()
        if (state.recentDumps.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterOption(stringResource(R.string.kind_all), selected = !openTasksOnly) { openTasksOnly = false }
                FilterOption(stringResource(R.string.today_open_tasks), selected = openTasksOnly) { openTasksOnly = true }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onReview) { Text(stringResource(R.string.today_review)) }
            }
        }
        val lines = Modifier.weight(1f)
        when {
            state.loading -> Column(lines) {}
            state.recentDumps.isEmpty() -> Message(R.string.today_empty_title, R.string.today_empty_body, lines)
            openTasksOnly && state.openTasks.isEmpty() ->
                Message(R.string.today_no_tasks_title, R.string.today_no_tasks_body, lines)
            openTasksOnly -> LazyColumn(lines.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                itemsIndexed(state.openTasks, key = { _, task -> task.id }) { index, task ->
                    ItemRow(
                        item = task,
                        onDoneChange = { viewModel.setDone(task.id, it) },
                        startsLine = index == 0,
                        onClick = { onOpenDump(task.dumpId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            // Laid out from the bottom, so the newest dump is always next to the capture bar.
            else -> LazyColumn(lines.fillMaxSize(), rememberMoreAtEnd(viewModel::showMore), reverseLayout = true) {
                state.recentDumps.forEachIndexed { index, dump ->
                    val older = state.recentDumps.getOrNull(index + 1)
                    val day = dump.dump.createdAt.toDay()
                    dumpRows(
                        dump = dump,
                        isOldest = older == null,
                        startsDay = older?.dump?.createdAt?.toDay() != day && day != LocalDate.now(),
                        onDoneChange = viewModel::setDone,
                        onOpen = { onOpenDump(dump.dump.id) },
                    )
                }
            }
        }
        CaptureBar(stringResource(R.string.action_speak), onCapture)
    }
}

/** Asks for older dumps shortly before the owner has scrolled to the last one. */
@Composable
private fun rememberMoreAtEnd(showMore: () -> Unit): LazyListState {
    val list = rememberLazyListState()
    val nearEnd by remember(list) {
        derivedStateOf {
            val layout = list.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - ROWS_AHEAD
        }
    }
    // The number of rows is a key too, because the end can still be in sight after more have come.
    val rows by remember(list) { derivedStateOf { list.layoutInfo.totalItemsCount } }
    LaunchedEffect(nearEnd, rows) { if (nearEnd && rows > 0) showMore() }
    return list
}

private const val ROWS_AHEAD = 10

/** Adds the rows of one dump from the bottom up, because the list is laid out in reverse. */
private fun LazyListScope.dumpRows(
    dump: DumpWithItems,
    isOldest: Boolean,
    startsDay: Boolean,
    onDoneChange: (Long, Boolean) -> Unit,
    onOpen: () -> Unit,
) {
    val id = dump.dump.id
    if (dump.items.isEmpty()) {
        item(key = "words-$id") { UnsortedRow(dump, onOpen, Modifier.animateItem()) }
    }
    dump.items.sortedByDescending(ItemEntity::position).forEach { item ->
        item(key = "item-${item.id}") {
            ItemRow(
                item = item,
                onDoneChange = { onDoneChange(item.id, it) },
                onClick = onOpen,
                modifier = Modifier.animateItem(),
            )
        }
    }
    item(key = "dump-$id") {
        DumpStart(dump, startsLine = isOldest && !startsDay, onOpen = onOpen, modifier = Modifier.animateItem())
    }
    if (startsDay) {
        item(key = "day-$id") { DayRow(dump.dump.createdAt, startsLine = isOldest, modifier = Modifier.animateItem()) }
    }
}

@Composable
private fun TodayHeader(onOpenLibrary: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    Row(Modifier.padding(start = 24.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                text = DateUtils.formatDateTime(context, now, DateUtils.FORMAT_SHOW_WEEKDAY),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = DateUtils.formatDateTime(context, now, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onOpenLibrary) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.nav_library))
        }
        IconButton(onClick = onOpenSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.nav_settings))
        }
    }
}

@Composable
private fun DayRow(time: Long, startsLine: Boolean, modifier: Modifier = Modifier) {
    LineRow(LineMark.NONE, modifier, startsLine, firstLine = MaterialTheme.typography.titleLarge) {
        Text(
            text = DateUtils.formatDateTime(
                LocalContext.current,
                time,
                DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR,
            ),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun DumpStart(dump: DumpWithItems, startsLine: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LineRow(
        mark = LineMark.START,
        modifier = modifier.clickable(onClick = onOpen),
        startsLine = startsLine,
        trailing = {
            // A recording has no words to copy until it is turned into text.
            if (dump.dump.transcript.isNotEmpty()) {
                TextButton(onClick = rememberCopyAllAction(dump)) {
                    Text(
                        stringResource(R.string.action_copy_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    ) {
        Text(
            text = DateUtils.formatDateTime(LocalContext.current, dump.dump.createdAt, DateUtils.FORMAT_SHOW_TIME),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** A dump that is still being sorted, or could not be: the words as they were said. */
@Composable
private fun UnsortedRow(dump: DumpWithItems, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LineRow(
        mark = LineMark.TALK,
        modifier = modifier.clickable(onClick = onOpen),
        trailing = { if (dump.dump.transcript.isNotEmpty()) CopyButton(dump.dump.transcript) },
    ) {
        Text(
            dump.dump.transcript.ifEmpty { stringResource(R.string.recording_title) },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun Message(title: Int, body: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Bottom) {
        LineRow(LineMark.TALK, startsLine = true, firstLine = MaterialTheme.typography.headlineSmall) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = 16.dp),
            )
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 16.dp, top = 4.dp, bottom = 24.dp),
            )
        }
    }
}

private fun Long.toDay(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
