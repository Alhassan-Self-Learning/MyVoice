package com.myvoice.app.ui.shortcut

import android.os.Build
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.shortcut.AssistantShortcut
import com.myvoice.app.shortcut.PhoneMaker
import com.myvoice.app.shortcut.askToAddTile
import com.myvoice.app.shortcut.askToAddWidget
import com.myvoice.app.shortcut.canAskToAddWidget
import com.myvoice.app.shortcut.openAssistantSettings
import com.myvoice.app.shortcut.openPhoneSettings
import com.myvoice.app.shortcut.openXiaomiPermissions
import com.myvoice.app.ui.components.LineMark
import com.myvoice.app.ui.components.LineRow
import com.myvoice.app.ui.components.OutlinedGroup
import com.myvoice.app.ui.components.RowOutline
import com.myvoice.app.ui.components.ScreenHeader

/** How to make the power button open MyVoice on this phone, and what to use if it won't. */
@Composable
fun ShortcutScreen(shortcut: AssistantShortcut, onBack: () -> Unit, maker: PhoneMaker = PhoneMaker.current) {
    val state by shortcut.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // The owner leaves for the phone's settings and comes back, with nothing to announce the change.
    LifecycleResumeEffect(shortcut) {
        shortcut.refresh()
        onPauseOrDispose {}
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        ScreenHeader(stringResource(R.string.shortcut_title), onBack)
        Text(
            stringResource(R.string.shortcut_intro),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Step(
            title = stringResource(R.string.shortcut_assistant_title),
            body = stringResource(
                if (state.isAssistant) R.string.shortcut_assistant_done else R.string.shortcut_assistant_body,
            ),
            done = state.isAssistant,
            startsLine = true,
            action = stringResource(R.string.shortcut_assistant_open).takeUnless { state.isAssistant },
            onAction = context::openAssistantSettings,
        )
        Step(
            title = stringResource(R.string.shortcut_button_title),
            body = stringResource(
                when (maker) {
                    PhoneMaker.XIAOMI -> R.string.shortcut_button_xiaomi
                    PhoneMaker.SAMSUNG -> R.string.shortcut_button_samsung
                    PhoneMaker.OTHER -> R.string.shortcut_button_other
                },
            ),
            action = stringResource(R.string.shortcut_button_open),
            onAction = context::openPhoneSettings,
        )
        if (maker == PhoneMaker.XIAOMI) {
            Step(
                title = stringResource(R.string.shortcut_xiaomi_title),
                body = stringResource(R.string.shortcut_xiaomi_body),
                action = stringResource(R.string.shortcut_xiaomi_open),
                onAction = context::openXiaomiPermissions,
            )
        }
        val usedAt = state.lastUsedAt?.takeIf { state.isAssistant }
        Step(
            title = stringResource(R.string.shortcut_try_title),
            body = if (usedAt == null) {
                stringResource(R.string.shortcut_try_body)
            } else {
                stringResource(R.string.shortcut_try_done, DateUtils.getRelativeTimeSpanString(usedAt).toString())
            },
            done = usedAt != null,
        )
        OtherWays()
    }
}

/** @param done null for a step the app has no way of checking. */
@Composable
private fun Step(
    title: String,
    body: String,
    done: Boolean? = null,
    startsLine: Boolean = false,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val doneText = stringResource(R.string.item_done)
    LineRow(
        mark = when (done) {
            true -> LineMark.DONE
            false -> LineMark.TASK
            null -> LineMark.START
        },
        startsLine = startsLine,
        outline = RowOutline.WHOLE,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics {
                heading()
                if (done == true) stateDescription = doneText
            },
        )
        StepBody(body)
        if (action != null) StepButton(action, onAction)
    }
}

/** What to use when the phone keeps the power button for itself. */
@Composable
private fun OtherWays() {
    val context = LocalContext.current
    Text(
        stringResource(R.string.shortcut_other_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(start = 24.dp, end = 24.dp, top = 24.dp)
            .semantics { heading() },
    )
    Text(
        stringResource(R.string.shortcut_other_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
    OtherWay(R.string.shortcut_tile_title, R.string.shortcut_tile_body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            StepButton(stringResource(R.string.shortcut_tile_add), context::askToAddTile)
        }
    }
    OtherWay(R.string.shortcut_widget_title, R.string.shortcut_widget_body) {
        if (context.canAskToAddWidget()) {
            StepButton(stringResource(R.string.shortcut_widget_add), context::askToAddWidget)
        }
    }
    OtherWay(R.string.shortcut_icon_title, R.string.shortcut_icon_body) {}
}

@Composable
private fun OtherWay(title: Int, body: Int, button: @Composable () -> Unit) {
    OutlinedGroup {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            StepBody(stringResource(body))
            button()
        }
    }
}

@Composable
private fun StepBody(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = 2.dp, end = 8.dp),
)

@Composable
private fun StepButton(text: String, onClick: () -> Unit) = FilledTonalButton(
    onClick = onClick,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.padding(top = 8.dp),
) {
    Text(text)
}
