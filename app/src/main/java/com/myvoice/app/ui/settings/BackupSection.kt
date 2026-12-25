package com.myvoice.app.ui.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myvoice.app.R
import com.myvoice.app.backup.BackupState
import com.myvoice.app.backup.Backups
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.voice.Recordings
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything stays on the phone, so this is the only way to a new one. */
@Composable
fun BackupSection(backups: Backups) {
    val state by backups.state.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(CreateDocument("application/zip")) { it?.let(backups::save) }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { it?.let(backups::restore) }
    val working = state == BackupState.Working

    SettingRow(stringResource(R.string.settings_backup), stringResource(R.string.settings_backup_body))
    // Not in the language of the phone, so that the files sort by day anywhere.
    SettingButton(stringResource(R.string.settings_backup_save), !working) { save.launch("MyVoice-${LocalDate.now()}.zip") }
    // Some file apps don't know what a zip is, so every file can be picked and the content is checked.
    SettingButton(stringResource(R.string.settings_backup_restore), !working) { restore.launch(arrayOf("*/*")) }
    when (val result = state) {
        BackupState.Idle -> Unit
        BackupState.Working -> SettingNote(stringResource(R.string.settings_backup_working))
        is BackupState.Saved ->
            SettingNote(pluralStringResource(R.plurals.settings_backup_saved, result.dumps, result.dumps))
        is BackupState.Restored ->
            SettingNote(pluralStringResource(R.plurals.settings_backup_restored, result.added, result.added))
        BackupState.NotABackup ->
            SettingNote(stringResource(R.string.settings_backup_wrong_file), MaterialTheme.colorScheme.error)
        BackupState.Failed -> SettingNote(stringResource(R.string.settings_backup_failed), MaterialTheme.colorScheme.error)
    }
}

/** Offers to free the space of recordings whose words are already text. Shows nothing when there are none. */
@Composable
fun RecordingSpace(recordings: Recordings, repository: DumpRepository) {
    val scope = rememberCoroutineScope()
    var size by remember { mutableLongStateOf(0) }
    suspend fun measure() {
        size = withContext(Dispatchers.IO) { recordings.sizeOfTranscribed() }
    }
    LaunchedEffect(recordings) { measure() }
    if (size == 0L) return
    SettingNote(stringResource(R.string.settings_recordings, Formatter.formatShortFileSize(LocalContext.current, size)))
    SettingButton(stringResource(R.string.settings_recordings_delete)) {
        scope.launch {
            repository.deleteTranscribedRecordings()
            measure()
        }
    }
}
