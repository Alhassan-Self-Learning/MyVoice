package com.myvoice.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.myvoice.app.R
import com.myvoice.app.data.DumpRepository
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
import com.myvoice.app.ui.navigation.Today
import com.myvoice.app.ui.navigation.TopLevel
import com.myvoice.app.ui.navigation.goBack
import com.myvoice.app.ui.navigation.switchTo
import com.myvoice.app.ui.settings.SettingsScreen
import com.myvoice.app.ui.today.TodayScreen
import com.myvoice.app.ui.today.TodayViewModel

@Composable
fun MyVoiceApp(repository: DumpRepository) {
    val backStack = rememberNavBackStack(Today)
    val currentTab = TopLevel.entries.find { it.key == backStack.lastOrNull() }

    Scaffold(
        bottomBar = {
            if (currentTab != null) {
                NavigationBar {
                    TopLevel.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == currentTab,
                            onClick = { backStack.switchTo(tab) },
                            icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentTab == TopLevel.TODAY || currentTab == TopLevel.LIBRARY) {
                ExtendedFloatingActionButton(
                    onClick = { backStack.add(Capture) },
                    icon = {
                        // The button hides its text from screen readers, so the icon carries the name.
                        Icon(
                            painterResource(R.drawable.ic_mic),
                            contentDescription = stringResource(R.string.action_capture),
                        )
                    },
                    text = { Text(stringResource(R.string.action_capture)) },
                )
            }
        },
    ) { padding ->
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
                    )
                }
                entry<Library> {
                    LibraryScreen(
                        viewModel = viewModel { LibraryViewModel(repository) },
                        onOpenDump = { backStack.add(DumpDetail(it)) },
                    )
                }
                entry<Settings> { SettingsScreen() }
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
                        viewModel = viewModel { DumpDetailViewModel(key.dumpId, repository) },
                        onBack = { backStack.goBack() },
                    )
                }
            },
        )
    }
}
