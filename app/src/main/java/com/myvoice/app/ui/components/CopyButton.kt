package com.myvoice.app.ui.components

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.myvoice.app.R
import kotlinx.coroutines.launch

/** The one way to copy text in the app. Everything the app catches must offer it. */
@Composable
fun CopyButton(text: String, modifier: Modifier = Modifier, label: String = stringResource(R.string.action_copy)) {
    val copy = rememberCopyAction()
    IconButton(onClick = { copy(text) }, modifier = modifier) {
        Icon(painterResource(R.drawable.ic_copy), contentDescription = label)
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
