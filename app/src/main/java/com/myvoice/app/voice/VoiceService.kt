package com.myvoice.app.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.myvoice.app.MainActivity
import com.myvoice.app.MyVoiceApplication
import com.myvoice.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/** Keeps [VoiceCapture] listening with the screen off, and shows that it is. It ends with the dump. */
class VoiceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val voice by lazy { (application as MyVoiceApplication).container.voiceCapture }
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyVoice:listening")
            .apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.voice_channel), NotificationManager.IMPORTANCE_LOW),
        )
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION,
                notification(voice.state.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (e: RuntimeException) {
            // Android refuses when the app is no longer visible. Listening then lasts while the app is open.
            Log.w("VoiceService", "Not allowed in the background: ${e.javaClass.simpleName}")
            stopSelf()
            return
        }
        scope.launch {
            voice.state.distinctUntilChangedBy { it.phase }.collect { state ->
                if (state.phase == VoicePhase.LISTENING) wakeLock.acquire(LONGEST_DUMP) else wakeLock.release()
                if (voice.isActive) {
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(state))
                } else {
                    stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> voice.pause()
            ACTION_RESUME -> voice.resume()
            ACTION_DONE -> voice.finish()
        }
        return START_NOT_STICKY
    }

    /** The owner swiped the app away: keep what was said and stop listening. */
    override fun onTaskRemoved(rootIntent: Intent?) = voice.finish()

    override fun onDestroy() {
        scope.cancel()
        wakeLock.release()
        super.onDestroy()
    }

    private fun notification(state: VoiceState): Notification {
        val listening = state.phase == VoicePhase.LISTENING
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(getString(if (listening) R.string.voice_listening else R.string.voice_paused))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(listening)
            .setUsesChronometer(listening)
            .setWhen(System.currentTimeMillis() - state.elapsed(SystemClock.elapsedRealtime()))
            .addAction(
                if (listening) action(R.string.action_pause, ACTION_PAUSE) else action(R.string.action_resume, ACTION_RESUME),
            )
            .addAction(action(R.string.action_done, ACTION_DONE))
            .build()
    }

    private fun action(label: Int, action: String): NotificationCompat.Action {
        val intent = Intent(this, VoiceService::class.java).setAction(action)
        val pending = PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action(0, getString(label), pending)
    }

    companion object {
        private const val CHANNEL = "listening"
        private const val NOTIFICATION = 1
        private const val ACTION_PAUSE = "com.myvoice.app.PAUSE"
        private const val ACTION_RESUME = "com.myvoice.app.RESUME"
        private const val ACTION_DONE = "com.myvoice.app.DONE"
        private const val LONGEST_DUMP = 3 * 60 * 60_000L

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, VoiceService::class.java))
            } catch (e: IllegalStateException) {
                Log.w("VoiceService", "Could not start: ${e.javaClass.simpleName}")
            }
        }
    }
}
