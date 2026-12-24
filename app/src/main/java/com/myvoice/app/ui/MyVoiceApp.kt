package com.myvoice.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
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
import com.myvoice.app.ui.today.TodayScreen
import com.myvoice.app.ui.today.TodayViewModel

@Composable
fun MyVoiceApp(container: AppContainer, requestedDump: Long? = null, onDumpShown: () -> Unit = {}) {
    val repository = container.dumpRepository
    val backStack = rememberNavBackStack(Today)

    LaunchedEffect(requestedDump) {
        if (requestedDump != null) {
            while (backStack.size > 1) backStack.goBack()
            backStack.add(DumpDetail(requestedDump))
            onDumpShown()
        }
    }

    Scaffold { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.goBack() },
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
                        onBack = { backStack.goBack() },
                        onOpenDump = { backStack.add(DumpDetail(it)) },
                    )
                }
                entry<Settings> {
                    SettingsScreen(
                        viewModel = viewModel { SettingsViewModel(container.aiSettings, container.geminiApi) },
                        onBack = { backStack.goBack() },
                        shortcutSection = {
                            ShortcutSetting(container.assistantShortcut) { backStack.add(Shortcut) }
                        },
                    )
                }
                entry<Shortcut> {
                    ShortcutScreen(container.assistantShortcut, onBack = { backStack.goBack() })
                }
                entry<Capture> {
                    CaptureScreen(
                        viewModel = viewModel { CaptureViewModel(repository) },
                        onBack = { backStack.goBack() },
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
                        onBack = { backStack.goBack() },
                    )
                }
            },
        )
    }
}
