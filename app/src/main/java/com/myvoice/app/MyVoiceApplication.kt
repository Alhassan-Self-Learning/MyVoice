package com.myvoice.app

import android.app.Application

class MyVoiceApplication : Application() {
    val container by lazy { AppContainer(this) }
}
