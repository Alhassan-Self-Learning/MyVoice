package com.myvoice.app

import android.content.Context
import com.myvoice.app.data.DumpRepository
import com.myvoice.app.data.local.MyVoiceDatabase
import com.myvoice.app.domain.organize.OnDeviceOrganizer
import com.myvoice.app.domain.organize.Organizer

/** Builds the app's shared objects by hand. Everything is created on first use. */
class AppContainer(context: Context) {
    private val database by lazy { MyVoiceDatabase.open(context.applicationContext) }

    private val organizer: Organizer by lazy { OnDeviceOrganizer() }

    val dumpRepository by lazy { DumpRepository(database.dumpDao(), organizer) }
}
