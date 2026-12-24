package com.myvoice.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.myvoice.app.AppContainer
import com.myvoice.app.ui.capture.CaptureScreen
import com.myvoice.app.ui.capture.CaptureViewModel
import com.myvoice.app.ui.detail.DumpDetailScreen
import com.myvoice.app.ui.detail.DumpDetailViewModel
import com.myvoice.app.ui.library.LibraryScreen
import com.myvoice.app.ui.library.LibraryViewModel
import com.myvoice.app.ui.navigation.Capture
import com.myvoice.app.ui.navigation.DumpDetail
import com.myvoice.app.ui.navigation.Library
import com.myvoice.app.ui.navigation.Settings
import com.myvoice.app.ui.navigation.Shortcut
import com.myvoice.app.ui.navigation.Today
import com.myvoice.app.ui.navigation.goBack
import com.myvoice.app.ui.settings.SettingsScreen
import com.myvoice.app.ui.settings.SettingsViewModel
import com.myvoice.app.ui.shortcut.ShortcutPromptRow
import com.myvoice.app.ui.shortcut.ShortcutScreen
import com.myvoice.app.ui.shortcut.ShortcutSetting
import com.myvoice.app.ui.theme.voice
import com.myvoice.app.ui.today.TodayScreen
import com.myvoice.app.ui.today.TodayViewModel
import com.myvoice.app.voice.VoicePhase
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun MyVoiceApp(container: AppContainer, requestedDump: Long? = null, onDumpShown: () -> Unit = {}) {
    val repository = container.dumpRepository
    val voice = container.voiceCapture
    val backStack = rememberNavBackStack(Today)
    val phaseNow = remember(voice) { voice.state.value.phase }
    val voicePhase by remember(voice) { voice.state.map { it.phase }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(phaseNow)

    LaunchedEffect(requestedDump) {
        if (requestedDump != null) {
            while (backStack.size > 1) backStack.goBack()
            backStack.add(DumpDetail(requestedDump))
            onDumpShown()
        }
    }

    fun goBack() {
        // Leaving while it listens keeps what was said.
        if (backStack.lastOrNull() == Capture) voice.finish()
        backStack.goBack()
    }

    // The app was closed and opened again while the service kept listening.
    LaunchedEffect(Unit) {
        if (voice.isActive && backStack.lastOrNull() != Capture) backStack.add(Capture)
    }

    // The listening colour also fills the space behind the status and navigation bars.
    val listening = voicePhase != VoicePhase.IDLE && backStack.lastOrNull() == Capture
    val background by animateColorAsState(
        if (listening) MaterialTheme.voice.listening else MaterialTheme.colorScheme.background,
        label = "background",
    )

    Scaffold(containerColor = background) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = ::goBack,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<Today> {
                    TodayScreen(
                        viewModel = viewModel { TodayViewModel(repository) },
                        onOpenDump = { backStack.add(DumpDetail(it)) },
                        onCapture = { backStack.add(Capture) },
                        onOpenLibrary = { backStack.add(Library) },
                        onOpenSettings = { backStack.add(Settings) },
                        prompt = { ShortcutPromptRow(container.assistantShortcut) { backStack.add(Shortcut) } },
                    )
                }
                entry<Library> {
                    LibraryScreen(
                        viewModel = viewModel { LibraryViewModel(repository) },
                        onBack = ::goBack,
                        onOpenDump = { backStack.add(DumpDetail(it)) },
                    )
                }
                entry<Settings> {
                    SettingsScreen(
                        viewModel = viewModel { SettingsViewModel(container.aiSettings, container.geminiApi) },
                        onBack = ::goBack,
                        shortcutSection = {
                            ShortcutSetting(container.assistantShortcut) { backStack.add(Shortcut) }
                        },
                    )
                }
                entry<Shortcut> {
                    ShortcutScreen(container.assistantShortcut, onBack = ::goBack)
                }
                entry<Capture> {
                    CaptureScreen(
                        viewModel = viewModel { CaptureViewModel(repository, voice) },
                        onBack = ::goBack,
                        onSaved = { dumpId ->
                            backStack.goBack()
                            backStack.add(DumpDetail(dumpId))
                        },
                    )
                }
                entry<DumpDetail> { key ->
                    DumpDetailScreen(
                        viewModel = viewModel {
                            DumpDetailViewModel(key.dumpId, repository, container.organizer, container.aiSettings)
                        },
                        onBack = ::goBack,
                    )
                }
            },
        )
    }
}
