package com.myvoice.app.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import android.os.SystemClock
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.log10
import kotlin.math.sqrt

internal const val SAMPLE_RATE = 16_000
internal const val BYTES_PER_SECOND = SAMPLE_RATE * 2
internal const val WAV_HEADER = 44

/** Voice recordings in the app's private storage, made only when speech could not be turned into words. */
class Recordings(private val folder: File) {
    fun file(name: String) = File(folder, name)

    fun newFile(now: Long): File {
        folder.mkdirs()
        return file("voice-$now.wav")
    }

    fun delete(name: String) {
        file(name).delete()
    }

    fun exists(name: String) = file(name).exists()

    fun sizeOfTranscribed(): Long = folder.listFiles { file -> isTranscribed(file.name) }.orEmpty().sumOf(File::length)

    /** Marks a recording whose words are in its dump. Returns the new name. */
    fun markTranscribed(name: String): String {
        val done = name.removeSuffix(".wav") + TRANSCRIBED
        return if (file(name).renameTo(file(done))) done else name
    }

    companion object {
        private const val TRANSCRIBED = "-text.wav"

        private val NAME = Regex("""voice-\d+(-text)?\.wav""")

        /** A backup comes from outside the app, so its file names can't be trusted. */
        fun isRecordingName(name: String) = NAME.matches(name)

        fun isTranscribed(name: String) = name.endsWith(TRANSCRIBED)
    }
}

/** Records the microphone to a file, for when no speech recognizer works. */
interface VoiceRecorder {
    /**
     * Records to [file], adding to it when it already has sound. Returns false when the microphone can't be used.
     * [onLevel] gets the loudness from 0 to 1 on another thread.
     */
    fun start(file: File, onLevel: (Float) -> Unit): Boolean

    /** Returns once everything heard is in the file. */
    fun stop()
}

class WavRecorder : VoiceRecorder {
    private var recorder: AudioRecord? = null
    private var writer: Thread? = null

    @Volatile
    private var recording = false

    // The capture screen asks for the permission before anything starts.
    @SuppressLint("MissingPermission")
    override fun start(file: File, onLevel: (Float) -> Unit): Boolean {
        stop()
        val smallest = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (smallest <= 0) return false
        val record = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, CHANNEL, ENCODING, maxOf(smallest, BYTES_PER_SECOND))
        } catch (_: RuntimeException) {
            return false
        }
        val started = record.state == AudioRecord.STATE_INITIALIZED && runCatching {
            record.startRecording()
            record.recordingState == AudioRecord.RECORDSTATE_RECORDING
        }.getOrDefault(false)
        if (!started) {
            record.release()
            return false
        }
        recorder = record
        recording = true
        writer = thread(name = "voice-recorder") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            try {
                write(record, file, onLevel)
            } catch (_: IOException) {
                // The phone is out of space. What was written so far stays playable.
            }
        }
        return true
    }

    override fun stop() {
        recording = false
        writer?.join()
        writer = null
        recorder?.release()
        recorder = null
    }

    private fun write(record: AudioRecord, file: File, onLevel: (Float) -> Unit) {
        val buffer = ByteArray(BYTES_PER_SECOND / 20)
        WavWriter(file).use { wav ->
            while (recording) {
                val read = record.read(buffer, 0, buffer.size)
                if (read < 0) break
                wav.write(buffer, read)
                onLevel(loudness(buffer, read))
            }
            // Take what the phone still holds, at most a second, so the last word is not cut.
            record.stop()
            for (i in 0 until BYTES_PER_SECOND / buffer.size) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_NON_BLOCKING)
                if (read <= 0) break
                wav.write(buffer, read)
            }
        }
    }

    private companion object {
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}

/** Writes 16 kHz mono sound and keeps the header right as it grows, so a crash leaves a playable file. */
internal class WavWriter(file: File) : AutoCloseable {
    private val out = RandomAccessFile(file, "rw")
    private var headerAt = 0L

    init {
        if (out.length() < WAV_HEADER) writeHeader()
        out.seek(out.length())
    }

    fun write(sound: ByteArray, length: Int) {
        out.write(sound, 0, length)
        val now = SystemClock.elapsedRealtime()
        if (now - headerAt > 1_000) {
            headerAt = now
            writeHeader()
        }
    }

    override fun close() {
        writeHeader()
        out.close()
    }

    private fun writeHeader() {
        val sound = (out.length() - WAV_HEADER).coerceAtLeast(0).toInt()
        val header = ByteBuffer.allocate(WAV_HEADER).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(sound + WAV_HEADER - 8).put("WAVE".toByteArray())
            .put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(SAMPLE_RATE).putInt(BYTES_PER_SECOND).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(sound)
        out.seek(0)
        out.write(header.array())
        out.seek(out.length())
    }
}

/** Loudness of 16-bit sound from 0 (quiet room) to 1 (close, clear voice). */
internal fun loudness(sound: ByteArray, length: Int): Float {
    val samples = length / 2
    if (samples == 0) return 0f
    var sum = 0.0
    for (i in 0 until samples) {
        val value = (sound[2 * i + 1].toInt() shl 8) or (sound[2 * i].toInt() and 0xFF)
        sum += value.toDouble() * value
    }
    val level = 20 * log10((sqrt(sum / samples) / Short.MAX_VALUE).coerceAtLeast(1e-6))
    return ((level + 50) / 40).coerceIn(0.0, 1.0).toFloat()
}
