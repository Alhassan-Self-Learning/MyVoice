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
import com.myvoice.app.ui.MyVoiceApp
import com.myvoice.app.ui.theme.MyVoiceTheme

class MainActivity : ComponentActivity() {
    /** A dump to show, asked for from outside this window and not shown yet. */
    private var requestedDump by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated window restores its own screens, so the request it began with is already met.
        if (savedInstanceState == null) requestedDump = intent.dumpId()
        val container = (application as MyVoiceApplication).container
        setContent {
            MyVoiceTheme {
                MyVoiceApp(container, requestedDump, onDumpShown = { requestedDump = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dumpId()?.let { requestedDump = it }
    }

    companion object {
        private const val DUMP_ID = "dump_id"

        fun openDump(context: Context, dumpId: Long): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(DUMP_ID, dumpId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        private fun Intent.dumpId(): Long? = getLongExtra(DUMP_ID, 0).takeIf { it > 0 }
    }
}
