package com.myvoice.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.theme.voice

/**
 * One sorted item on the voice line, with its copy button. Tapping a task's mark finishes it.
 *
 * @param action a button under the text.
 * @param onClickLabel says what [onClick] does, for screen readers.
 */
@Composable
fun ItemRow(
    item: ItemEntity,
    onDoneChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    startsLine: Boolean = false,
    tags: List<String> = emptyList(),
    onClickLabel: String? = null,
    action: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val done = item.completedAt != null
    LineRow(
        mark = item.lineMark,
        modifier = if (onClick != null) modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else modifier,
        startsLine = startsLine,
        markAction = if (item.kind == ItemKind.TASK) {
            { DoneToggle(done, onDoneChange) }
        } else {
            null
        },
        trailing = { CopyButton(item.copyText { fullDueText(context, it) }) },
    ) {
        Text(
            text = item.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (item.kind == ItemKind.JOURNAL) FontWeight.Normal else null,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        val due = item.dueAt.takeIf { !done }
        val about = if (due != null) dueText(due) else stringResource(if (done) R.string.item_done else item.kind.itemLabel)
        Text(
            text = if (item.pinned) stringResource(R.string.item_pinned, about) else about,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (due != null) FontWeight.Bold else null,
            color = if (due != null) MaterialTheme.voice.reminder else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (tags.isNotEmpty()) {
            Text(
                text = tags.joinToString("  ") { "#$it" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        action()
    }
}

private val ItemEntity.lineMark: LineMark
    get() = when (kind) {
        ItemKind.TASK -> when {
            completedAt != null -> LineMark.DONE
            dueAt != null -> LineMark.REMINDER
            else -> LineMark.TASK
        }
        ItemKind.IDEA -> LineMark.IDEA
        ItemKind.NOTE -> LineMark.NOTE
        ItemKind.JOURNAL -> LineMark.TALK
    }

/** The line itself draws the mark; this only makes it tappable. */
@Composable
private fun DoneToggle(done: Boolean, onDoneChange: (Boolean) -> Unit) {
    val description = stringResource(R.string.action_mark_done)
    Box(
        Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = onDoneChange)
            .semantics { contentDescription = description },
    )
}
