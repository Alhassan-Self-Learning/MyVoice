package com.myvoice.app.ui.components

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** @param inDialog picks a colour that shows on a dialog, which has the usual one as its background. */
@Composable
fun FilterOption(label: String, selected: Boolean, inDialog: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.titleSmall) },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = colors.onSurfaceVariant,
            selectedContainerColor = if (inDialog) colors.surface else colors.surfaceContainerHigh,
            selectedLabelColor = colors.onSurface,
        ),
        border = null,
    )
}
