package com.myvoice.app.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import com.myvoice.app.R
import com.myvoice.app.data.local.ItemEntity
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.sections.LocalSections
import com.myvoice.app.ui.theme.appearance
import com.myvoice.app.ui.theme.fill
import com.myvoice.app.ui.theme.voice

/**
 * One sorted item on the voice line, with its copy button. Tapping a task's mark finishes it.
 *
 * @param field makes the text a field to write in. What the row says about the item is then left to its controls.
 * @param action a button under the text.
 * @param showSection names the section the item is in, for lists that hold more than one.
 * @param onClickLabel says what [onClick] does, for screen readers.
 * @param onLongClick opens the choice of a section. It works only together with [onClick].
 */
@Composable
fun ItemRow(
    item: ItemEntity,
    onDoneChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    startsLine: Boolean = false,
    outline: RowOutline = RowOutline.WHOLE,
    tags: List<String> = emptyList(),
    showSection: Boolean = true,
    field: TextFieldState? = null,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val done = item.completedAt != null
    LineRow(
        mark = item.lineMark,
        modifier = if (onClick == null) {
            modifier
        } else {
            modifier.combinedClickable(
                onClickLabel = onClickLabel,
                onLongClickLabel = stringResource(R.string.section_pick).takeIf { onLongClick != null },
                onLongClick = onLongClick,
                onClick = onClick,
            )
        },
        startsLine = startsLine,
        outline = outline,
        fill = item.color.fill,
        markAction = if (item.kind == ItemKind.TASK) {
            { DoneToggle(done, onDoneChange) }
        } else {
            null
        },
        trailing = { CopyButton(item.copyText { fullDueText(context, it) }) },
    ) {
        val thin = item.kind == ItemKind.JOURNAL || !MaterialTheme.appearance.boldNotes
        val style = MaterialTheme.typography.titleMedium.merge(
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Normal.takeIf { thin },
        )
        if (field != null) {
            val label = stringResource(R.string.edit_text)
            BasicTextField(
                state = field,
                textStyle = style,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label },
            )
        } else {
            Text(item.text, style = style)
            About(item, showSection)
        }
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

/** The line under the text: the kind or the time, and the section. */
@Composable
private fun About(item: ItemEntity, showSection: Boolean) {
    val done = item.completedAt != null
    val due = item.dueAt.takeIf { !done }
    val about = if (due != null) dueText(due) else stringResource(if (done) R.string.item_done else item.kind.itemLabel)
    val section = if (showSection) LocalSections.current.find { it.id == item.sectionId } else null
    Text(
        text = buildAnnotatedString {
            append(if (item.pinned) stringResource(R.string.item_pinned, about) else about)
            if (section != null) {
                withStyle(SpanStyle(MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) {
                    append(" · ")
                    append(section.name)
                }
            }
        },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (due != null) FontWeight.Bold else null,
        color = if (due != null) MaterialTheme.voice.reminder else MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
