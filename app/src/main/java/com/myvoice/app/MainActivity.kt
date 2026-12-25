package com.myvoice.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import com.myvoice.app.domain.CaptureSource
import com.myvoice.app.ui.MyVoiceApp
import com.myvoice.app.ui.navigation.DumpDetail
import com.myvoice.app.ui.navigation.Review
import com.myvoice.app.ui.theme.MyVoiceTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** A screen to show, asked for from outside this window and not shown yet. */
    private var requested by mutableStateOf<NavKey?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated window restores its own screens, so the request it began with is already met.
        if (savedInstanceState == null) handle(intent)
        val container = (application as MyVoiceApplication).container
        setContent {
            MyVoiceTheme {
                MyVoiceApp(container, requested, onRequestShown = { requested = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val shared = intent.takeIf { it.action == Intent.ACTION_SEND }?.getStringExtra(Intent.EXTRA_TEXT)
        when {
            // Opened again from the list of recent apps, with the request of the first time.
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> Unit
            !shared.isNullOrBlank() -> lifecycleScope.launch {
                val repository = (application as MyVoiceApplication).container.dumpRepository
                requested = DumpDetail(repository.capture(shared, CaptureSource.SHARED))
            }
            intent.getBooleanExtra(REVIEW, false) -> requested = Review
            else -> intent.getLongExtra(DUMP_ID, 0).takeIf { it > 0 }?.let { requested = DumpDetail(it) }
        }
    }

    companion object {
        private const val DUMP_ID = "dump_id"
        private const val REVIEW = "review"

        fun openDump(context: Context, dumpId: Long): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(DUMP_ID, dumpId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun openReview(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(REVIEW, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
