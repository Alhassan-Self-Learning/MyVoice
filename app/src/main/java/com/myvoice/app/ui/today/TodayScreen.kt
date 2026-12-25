package com.myvoice.app.ui.today

import android.text.format.DateUtils
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.data.local.SectionEntity
import com.myvoice.app.ui.components.CaptureBar
import com.myvoice.app.ui.components.CopyButton
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.ItemRow
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.RowOutline
import com.myvoice.app.ui.components.rememberCopyAction
import com.myvoice.app.ui.components.rememberCopyAllAction
import com.myvoice.app.ui.components.shareText
import com.myvoice.app.ui.sections.LocalSections
import com.myvoice.app.ui.sections.NewSectionDialog
import com.myvoice.app.ui.sections.SectionEditor
import com.myvoice.app.ui.sections.SectionPicker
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
    val sections = LocalSections.current
    var tab by rememberSaveable { mutableLongStateOf(ALL) }
    val section = sections.find { it.id == tab }
    val openTasksOnly = tab == OPEN_TASKS
    var addingSection by rememberSaveable { mutableStateOf(false) }
    var editingSection by rememberSaveable { mutableStateOf(false) }
    var filing by remember { mutableStateOf<ItemEntity?>(null) }

    Column(Modifier.fillMaxSize()) {
        TodayHeader(onOpenLibrary, onOpenSettings)
        prompt()
        if (state.recentDumps.isNotEmpty() || sections.isNotEmpty()) {
            Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val scroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fadeWhereMore(scroll)
                        .horizontalScroll(scroll)
                        .padding(start = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tab(stringResource(R.string.kind_all), selected = !openTasksOnly && section == null) { tab = ALL }
                    Tab(stringResource(R.string.today_open_tasks), selected = openTasksOnly) { tab = OPEN_TASKS }
                    sections.forEach { key(it.id) { Tab(it.name, selected = it == section) { tab = it.id } } }
                    IconButton(onClick = { addingSection = true }) {
                        Icon(
                            painterResource(R.drawable.ic_add),
                            contentDescription = stringResource(R.string.section_new),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onReview) { Text(stringResource(R.string.today_review)) }
            }
        }
        val lines = Modifier.weight(1f)
        when {
            state.loading -> Column(lines) {}
            section != null -> SectionItems(
                section = section,
                viewModel = viewModel,
                onEdit = { editingSection = true },
                onOpenDump = onOpenDump,
                onFile = { filing = it },
                modifier = lines,
            )
            state.recentDumps.isEmpty() -> Message(stringResource(R.string.today_empty_title), stringResource(R.string.today_empty_body), lines)
            openTasksOnly && state.openTasks.isEmpty() ->
                Message(stringResource(R.string.today_no_tasks_title), stringResource(R.string.today_no_tasks_body), lines)
            openTasksOnly -> LazyColumn(lines.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                itemsIndexed(state.openTasks, key = { _, task -> task.id }) { index, task ->
                    ItemRow(
                        item = task,
                        onDoneChange = { viewModel.setDone(task.id, it) },
                        startsLine = index == 0,
                        onLongClick = { filing = task },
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
                        onFile = { filing = it },
                        onOpen = { onOpenDump(dump.dump.id) },
                    )
                }
            }
        }
        CaptureBar(stringResource(R.string.action_speak), onCapture)
    }

    if (addingSection) {
        NewSectionDialog(
            onSave = { name ->
                viewModel.addSection(name) { tab = it }
                addingSection = false
            },
            onDismiss = { addingSection = false },
        )
    }
    if (editingSection && section != null) {
        val close = { editingSection = false }
        SectionEditor(
            section = section,
            onRename = {
                viewModel.renameSection(section.id, it)
                close()
            },
            onMoveToFront = {
                viewModel.moveSectionToFront(section.id)
                close()
            },
            onDelete = {
                viewModel.deleteSection(section.id)
                tab = ALL
                close()
            },
            onDismiss = close,
        )
    }
    filing?.let { item ->
        SectionPicker(
            current = item.sectionId,
            onPick = {
                viewModel.setSection(item.id, it)
                filing = null
            },
            onPickNew = { name ->
                viewModel.addSection(name) { viewModel.setSection(item.id, it) }
                filing = null
            },
            onDismiss = { filing = null },
        )
    }
}

/** What the tabs that are not a section have instead of its id. */
private const val ALL = 0L
private const val OPEN_TASKS = -1L

private val TabFade = 24.dp

/** Scrolls into sight when it is selected, as a new section is. */
@Composable
private fun Tab(label: String, selected: Boolean, onClick: () -> Unit) {
    val place = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val fade = with(LocalDensity.current) { TabFade.toPx() }
    LaunchedEffect(selected, size) {
        // With some room on both sides, so that the fading edge doesn't cover it.
        if (selected) place.bringIntoView(Rect(Offset.Zero, size.toSize()).inflate(fade))
    }
    Box(
        Modifier
            .bringIntoViewRequester(place)
            .onSizeChanged { size = it },
    ) { FilterOption(label, selected, onClick = onClick) }
}

/** Fades the edges behind which there is more to scroll to. */
private fun Modifier.fadeWhereMore(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val width = TabFade.toPx()
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun fade(left: Boolean) {
            val edge = if (left) 0f else size.width
            val inner = if (left) width else size.width - width
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = edge, endX = inner),
                topLeft = Offset(minOf(edge, inner), 0f),
                size = Size(width, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
        if (scroll.canScrollBackward) fade(left = !rtl)
        if (scroll.canScrollForward) fade(left = rtl)
    }

/** Everything in one of the owner's sections, with what is done at the end. */
@Composable
private fun SectionItems(
    section: SectionEntity,
    viewModel: TodayViewModel,
    onEdit: () -> Unit,
    onOpenDump: (Long) -> Unit,
    onFile: (ItemEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Null until the first result arrives.
    val loaded by remember(viewModel, section.id) { viewModel.sectionItems(section.id) }
        .collectAsStateWithLifecycle(null as List<ItemEntity>?)
    val items = loaded.orEmpty()
    Column(modifier) {
        Row(Modifier.padding(horizontal = 12.dp)) {
            TextButton(onClick = onEdit) { SmallAction(R.string.section_edit) }
            Spacer(Modifier.weight(1f))
            if (items.isNotEmpty()) {
                val copy = rememberCopyAction()
                val context = LocalContext.current
                TextButton(onClick = { copy(items.shareText(context)) }) { SmallAction(R.string.action_copy_all) }
            }
        }
        if (loaded?.isEmpty() == true) {
            Message(
                stringResource(R.string.section_empty_title),
                stringResource(R.string.section_empty_body, section.name),
                Modifier.weight(1f),
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                    ItemRow(
                        item = item,
                        onDoneChange = { viewModel.setDone(item.id, it) },
                        startsLine = index == 0,
                        showSection = false,
                        onLongClick = { onFile(item) },
                        onClick = { onOpenDump(item.dumpId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallAction(label: Int) = Text(
    stringResource(label),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurface,
)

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
    onFile: (ItemEntity) -> Unit,
    onOpen: () -> Unit,
) {
    val id = dump.dump.id
    if (dump.items.isEmpty()) {
        item(key = "words-$id") { UnsortedRow(dump, onOpen, Modifier.animateItem()) }
    }
    val last = dump.items.maxByOrNull(ItemEntity::position)
    dump.items.sortedByDescending(ItemEntity::position).forEach { item ->
        item(key = "item-${item.id}") {
            ItemRow(
                item = item,
                onDoneChange = { onDoneChange(item.id, it) },
                outline = if (item == last) RowOutline.BOTTOM else RowOutline.MIDDLE,
                onLongClick = { onFile(item) },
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
        outline = RowOutline.TOP,
        trailing = {
            // A recording has no words to copy until it is turned into text.
            if (dump.dump.transcript.isNotEmpty()) {
                TextButton(onClick = rememberCopyAllAction(dump)) {
                    SmallAction(R.string.action_copy_all)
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
        outline = RowOutline.BOTTOM,
        trailing = { if (dump.dump.transcript.isNotEmpty()) CopyButton(dump.dump.transcript) },
    ) {
        Text(
            dump.dump.transcript.ifEmpty { stringResource(R.string.recording_title) },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun Message(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Bottom) {
        LineRow(LineMark.TALK, startsLine = true, firstLine = MaterialTheme.typography.headlineSmall) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = 16.dp),
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 16.dp, top = 4.dp, bottom = 24.dp),
            )
        }
    }
}

private fun Long.toDay(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
