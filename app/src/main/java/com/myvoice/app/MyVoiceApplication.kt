package com.myvoice.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MyVoiceApplication : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Off the main thread, so that the first screen doesn't wait for it.
        val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        background.launch { container.reminders.start(background) }
    }
}
