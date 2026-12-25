package com.myvoice.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.myvoice.app.AppContainer
import com.myvoice.app.ui.capture.CaptureScreen
import com.myvoice.app.ui.capture.CaptureViewModel
import com.myvoice.app.ui.components.OutlinedGroup
import com.myvoice.app.ui.detail.DumpDetailScreen
import com.myvoice.app.ui.detail.DumpDetailViewModel
import com.myvoice.app.ui.library.LibraryScreen
import com.myvoice.app.ui.library.LibraryViewModel
import com.myvoice.app.ui.navigation.Capture
import com.myvoice.app.ui.navigation.DumpDetail
import com.myvoice.app.ui.navigation.Library
import com.myvoice.app.ui.navigation.Look
import com.myvoice.app.ui.navigation.Motion
import com.myvoice.app.ui.navigation.Review
import com.myvoice.app.ui.navigation.Settings
import com.myvoice.app.ui.navigation.Shortcut
import com.myvoice.app.ui.navigation.Today
import com.myvoice.app.ui.navigation.goBack
import com.myvoice.app.ui.review.ReviewScreen
import com.myvoice.app.ui.review.ReviewViewModel
import com.myvoice.app.ui.sections.LocalSections
import com.myvoice.app.ui.settings.AppearanceScreen
import com.myvoice.app.ui.settings.AppearanceSetting
import com.myvoice.app.ui.settings.BackupSection
import com.myvoice.app.ui.settings.RecordingSpace
import com.myvoice.app.ui.settings.ReminderSettingsSection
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

/** @param requested a screen asked for from outside, by a notification for example. */
@Composable
fun MyVoiceApp(container: AppContainer, requested: NavKey? = null, onRequestShown: () -> Unit = {}) {
    val repository = container.dumpRepository
    val voice = container.voiceCapture
    val backStack = rememberNavBackStack(Today)
    val phaseNow = remember(voice) { voice.state.value.phase }
    val voicePhase by remember(voice) { voice.state.map { it.phase }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(phaseNow)

    LaunchedEffect(requested) {
        if (requested != null) {
            while (backStack.size > 1) backStack.goBack()
            backStack.add(requested)
            onRequestShown()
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
        tween(Motion.DURATION),
        label = "background",
    )

    val sections by remember(repository) { repository.observeSections() }.collectAsStateWithLifecycle(emptyList())

    CompositionLocalProvider(LocalSections provides sections) {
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
                transitionSpec = { Motion.open(this) },
                popTransitionSpec = { Motion.close(this) },
                predictivePopTransitionSpec = { edge -> Motion.closeByDragging(this, edge) },
                entryProvider = entryProvider {
                    entry<Today> {
                        TodayScreen(
                            viewModel = viewModel { TodayViewModel(repository) },
                            onOpenDump = { dumpId, itemId -> backStack.add(DumpDetail(dumpId, itemId)) },
                            onCapture = { backStack.add(Capture) },
                            onOpenLibrary = { backStack.add(Library) },
                            onOpenSettings = { backStack.add(Settings) },
                            onReview = { backStack.add(Review) },
                            prompt = { ShortcutPromptRow(container.assistantShortcut) { backStack.add(Shortcut) } },
                        )
                    }
                    entry<Library> {
                        LibraryScreen(
                            viewModel = viewModel { LibraryViewModel(repository) },
                            onBack = ::goBack,
                            onOpenItem = { backStack.add(DumpDetail(it.dumpId, it.id)) },
                        )
                    }
                    entry<Settings> {
                        SettingsScreen(
                            viewModel = viewModel { SettingsViewModel(container.aiSettings, container.geminiApi) },
                            onBack = ::goBack,
                            firstSections = {
                                OutlinedGroup {
                                    AppearanceSetting(container.appearanceSettings) { backStack.add(Look) }
                                }
                                OutlinedGroup {
                                    ShortcutSetting(container.assistantShortcut) { backStack.add(Shortcut) }
                                }
                            },
                            moreSections = {
                                OutlinedGroup { ReminderSettingsSection(container.reminderSettings) }
                                OutlinedGroup {
                                    BackupSection(container.backups)
                                    RecordingSpace(container.recordings, repository)
                                }
                            },
                        )
                    }
                    entry<Look> {
                        AppearanceScreen(container.appearanceSettings, onBack = ::goBack)
                    }
                    entry<Review> {
                        ReviewScreen(
                            viewModel = viewModel { ReviewViewModel(repository) },
                            onBack = ::goBack,
                            onOpenItem = { backStack.add(DumpDetail(it.dumpId, it.id)) },
                        )
                    }
                    entry<Shortcut> {
                        ShortcutScreen(container.assistantShortcut, onBack = ::goBack)
                    }
                    entry<Capture>(metadata = Motion.fromBelow) {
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
                            openItemId = key.itemId,
                        )
                    }
                },
            )
        }
    }
}
