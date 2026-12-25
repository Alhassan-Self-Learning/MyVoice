package com.myvoice.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A colour the owner can choose, with a ring around the chosen one. */
@Composable
fun ColorDot(color: Color, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(40.dp)
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.onSurface else colors.outlineVariant, CircleShape)
            .padding(6.dp)
            .background(color, CircleShape),
    )
}
