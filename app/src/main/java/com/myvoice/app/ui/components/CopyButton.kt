package com.myvoice.app.ui.components

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.myvoice.app.R
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.domain.ItemKind
import com.myvoice.app.ui.detail.toShareText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The one way to copy text in the app. Everything the app catches must offer it. */
@Composable
fun CopyButton(
    text: String,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.action_copy),
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val copy = rememberCopyAction()
    // Counts taps while the tick shows, so that a second tap shows it for the full time again.
    var ticks by remember { mutableIntStateOf(0) }
    LaunchedEffect(ticks) {
        if (ticks > 0) {
            delay(1_500)
            ticks = 0
        }
    }
    IconButton(
        onClick = {
            copy(text)
            ticks++
        },
        modifier = modifier,
    ) {
        Icon(
            painterResource(if (ticks > 0) R.drawable.ic_check else R.drawable.ic_copy),
            contentDescription = label,
            tint = tint,
        )
    }
}

@Composable
fun rememberCopyAction(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, context, scope) {
        { text ->
            scope.launch {
                clipboard.setClipEntry(ClipData.newPlainText("MyVoice", text).toClipEntry())
                // Android 13 and later show their own confirmation.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

/** Copies a whole sorted dump as one plain text. */
@Composable
fun rememberCopyAllAction(dump: DumpWithItems): () -> Unit {
    val context = LocalContext.current
    val copy = rememberCopyAction()
    val names = ItemKind.entries.associateWith { stringResource(it.label) }
    return { copy(dump.toShareText(dueName = { fullDueText(context, it) }) { names.getValue(it) }) }
}
