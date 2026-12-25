package com.myvoice.app.backup

import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import android.util.Log
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.DumpWithItems
import com.myvoice.app.ui.components.shareText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface BackupState {
    data object Idle : BackupState
    data object Working : BackupState
    data class Saved(val dumps: Int) : BackupState

    /** @property added how many dumps were not on this phone yet. */
    data class Restored(val added: Int) : BackupState
    data object NotABackup : BackupState
    data object Failed : BackupState
}

/** Saves and restores backups in files the owner picks. It goes on when the settings are closed. */
class Backups(
    private val context: Context,
    private val repository: DumpRepository,
    private val file: BackupFile,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state = _state.asStateFlow()

    fun save(to: Uri) = run {
        val dumps = repository.allDumps()
        // "wt" also empties a file that was picked to be replaced.
        val out = context.contentResolver.openOutputStream(to, "wt") ?: throw IOException()
        file.write(BackupContent(dumps, repository.allSections()), dumps.toReadableText(), out)
        BackupState.Saved(dumps.size)
    }

    fun restore(from: Uri) = run {
        val input = context.contentResolver.openInputStream(from) ?: throw IOException()
        val content = file.read(input)
        BackupState.Restored(repository.restore(content.dumps, content.sections))
    }

    private fun run(work: suspend () -> BackupState) {
        if (_state.value == BackupState.Working) return
        _state.value = BackupState.Working
        scope.launch {
            _state.value = try {
                withContext(Dispatchers.IO) { work() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NotABackupException) {
                BackupState.NotABackup
            } catch (e: Exception) {
                Log.w("Backups", "Backup failed: ${e.javaClass.simpleName}")
                BackupState.Failed
            }
        }
    }

    /** Every dump with its day, what it was sorted into and the exact words. */
    private fun List<DumpWithItems>.toReadableText(): String = joinToString("\n\n", prefix = "# MyVoice\n\n") { saved ->
        val time = DateUtils.formatDateTime(
            context,
            saved.dump.createdAt,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME,
        )
        val sorted = saved.shareText(context).takeIf { saved.items.isNotEmpty() }
        listOfNotNull("## $time", sorted, "> ${saved.dump.transcript}").joinToString("\n\n")
    }
}
