package com.myvoice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.myvoice.app.ui.MyVoiceApp
import com.myvoice.app.ui.theme.MyVoiceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = (application as MyVoiceApplication).container.dumpRepository
        setContent {
            MyVoiceTheme {
                MyVoiceApp(repository)
            }
        }
    }
}
