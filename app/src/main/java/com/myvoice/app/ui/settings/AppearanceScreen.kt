package com.myvoice.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.ui.components.FilterOption
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.OutlinedGroup
import com.myvoice.app.ui.components.RowOutline
import com.myvoice.app.ui.components.ScreenHeader
import com.myvoice.app.ui.theme.Appearance
import com.myvoice.app.ui.theme.AppearanceSettings
import com.myvoice.app.ui.theme.Palette
import com.myvoice.app.ui.theme.TextSize
import com.myvoice.app.ui.theme.ThemeMode
import com.myvoice.app.ui.theme.swatch

/** How the app looks. Every choice shows at once, on this screen and the sample at its top. */
@Composable
fun AppearanceScreen(settings: AppearanceSettings, onBack: () -> Unit) {
    val now by settings.state.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(stringResource(R.string.appearance_title), onBack)
        Sample(now)
        Options(R.string.appearance_mode) {
            ThemeMode.entries.forEach {
                FilterOption(stringResource(it.label), selected = it == now.mode) { settings.set(now.copy(mode = it)) }
            }
        }
        Options(R.string.appearance_color) {
            Palette.entries.forEach {
                Swatch(it, selected = it == now.palette) { settings.set(now.copy(palette = it)) }
            }
        }
        Options(R.string.appearance_text_size) {
            TextSize.entries.forEach {
                FilterOption(stringResource(it.label), selected = it == now.textSize) {
                    settings.set(now.copy(textSize = it))
                }
            }
        }
        OutlinedGroup {
            SettingSwitch(stringResource(R.string.appearance_bold), now.boldNotes) { settings.set(now.copy(boldNotes = it)) }
            SettingSwitch(stringResource(R.string.appearance_outlines), now.outlines) { settings.set(now.copy(outlines = it)) }
        }
    }
}

@Composable
private fun Sample(appearance: Appearance) {
    val weight = if (appearance.boldNotes) null else FontWeight.Normal
    Column(Modifier.padding(vertical = 8.dp)) {
        LineRow(LineMark.TASK, startsLine = true, outline = RowOutline.WHOLE) {
            Text(stringResource(R.string.appearance_sample_task), style = MaterialTheme.typography.titleMedium, fontWeight = weight)
            SampleKind(R.string.item_task)
        }
        LineRow(LineMark.IDEA, outline = RowOutline.WHOLE) {
            Text(stringResource(R.string.appearance_sample_idea), style = MaterialTheme.typography.titleMedium, fontWeight = weight)
            SampleKind(R.string.item_idea)
        }
    }
}

@Composable
private fun SampleKind(kind: Int) = Text(
    stringResource(kind),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Options(title: Int, options: @Composable () -> Unit) {
    OutlinedGroup {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { options() }
        }
    }
}

@Composable
private fun Swatch(palette: Palette, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .widthIn(min = 62.dp)
            .padding(vertical = 8.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .border(if (selected) 3.dp else 1.dp, if (selected) colors.onSurface else colors.outlineVariant, CircleShape)
                .padding(6.dp)
                .background(palette.swatch, CircleShape),
        )
        Text(
            stringResource(palette.label),
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
        )
    }
}

/** The row in Settings that leads to this screen. */
@Composable
fun AppearanceSetting(settings: AppearanceSettings, onOpen: () -> Unit) {
    val now by settings.state.collectAsStateWithLifecycle()
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        val choices = listOf(now.mode.label, now.palette.label, now.textSize.label).map { stringResource(it) }
        SettingRow(stringResource(R.string.appearance_title), choices.joinToString(" · "))
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.appearance_mode_system
        ThemeMode.LIGHT -> R.string.appearance_mode_light
        ThemeMode.DARK -> R.string.appearance_mode_dark
        ThemeMode.BLACK -> R.string.appearance_mode_black
    }

private val Palette.label: Int
    get() = when (this) {
        Palette.PETROL -> R.string.appearance_petrol
        Palette.MIDNIGHT -> R.string.appearance_midnight
        Palette.PLUM -> R.string.appearance_plum
        Palette.FOREST -> R.string.appearance_forest
        Palette.GRAPHITE -> R.string.appearance_graphite
    }

private val TextSize.label: Int
    get() = when (this) {
        TextSize.SMALL -> R.string.appearance_text_small
        TextSize.NORMAL -> R.string.appearance_text_normal
        TextSize.LARGE -> R.string.appearance_text_large
        TextSize.LARGEST -> R.string.appearance_text_largest
    }
