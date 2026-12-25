package com.myvoice.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.myvoice.app.ui.theme.appearance

/** A hairline: it only separates, so it stays quieter than the voice line. */
internal val OutlineWidth = 1.dp

/**
 * Things that belong together, with a thin outline around them unless the owner has turned outlines off.
 * [content] lines up with the title of the screen when it starts 12 dp in.
 */
@Composable
fun OutlinedGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val outline = if (MaterialTheme.appearance.outlines) {
        Modifier.border(OutlineWidth, MaterialTheme.colorScheme.outlineVariant, shape)
    } else {
        Modifier
    }
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .then(outline)
            .clip(shape)
            .padding(vertical = 4.dp),
        content = content,
    )
}
