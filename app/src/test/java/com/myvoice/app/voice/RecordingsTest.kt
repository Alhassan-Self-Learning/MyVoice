package com.myvoice.app.voice

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val silence = { seconds: Double -> ByteArray((seconds * SAMPLE_RATE).toInt() * 2) }

    private fun voice(seconds: Double): ByteArray {
        val samples = (seconds * SAMPLE_RATE).toInt()
        val sound = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(samples) { sound.putShort((8_000 * sin(2 * PI * 220 * it / SAMPLE_RATE)).toInt().toShort()) }
        return sound.array()
    }

    private fun record(vararg sounds: ByteArray): File {
        val file = folder.newFile()
        WavWriter(file).use { wav -> sounds.forEach { wav.write(it, it.size) } }
        return file
    }

    private fun soundLength(file: File) =
        ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).getInt(WAV_HEADER - 4)

    @Test
    fun `a paused recording goes on in the same file`() {
        val file = record(voice(1.0))
        WavWriter(file).use { it.write(voice(0.5), SAMPLE_RATE) }

        assertEquals(BYTES_PER_SECOND * 3 / 2, soundLength(file))
        assertEquals(WAV_HEADER + BYTES_PER_SECOND * 3L / 2, file.length())
    }

    @Test
    fun `cuts at pauses and leaves out silence`() {
        val file = record(silence(3.0), voice(2.0), silence(0.3), voice(1.0), silence(5.0), voice(1.0))

        val parts = splitAtPauses(file)

        assertEquals(2, parts.size)
        // The short break stays inside the first part, with the pause that ended it.
        assertEquals(4.3, parts[0].length.toDouble() / BYTES_PER_SECOND, 0.2)
        assertEquals(1.0, parts[1].length.toDouble() / BYTES_PER_SECOND, 1.1)
        assertEquals(file.length() - WAV_HEADER, parts[1].start + parts[1].length)
    }

    @Test
    fun `endless speech is still cut, without losing any of it`() {
        val parts = splitAtPauses(record(voice(100.0)))

        assertEquals(3, parts.size)
        assertEquals(100L * BYTES_PER_SECOND, parts.sumOf { it.length })
    }

    @Test
    fun `remembers which recordings were turned into text`() {
        val recordings = Recordings(folder.root)
        val file = recordings.newFile(5).apply { writeText("sound") }

        assertFalse(Recordings.isTranscribed(file.name))
        val done = recordings.markTranscribed(file.name)
        assertTrue(Recordings.isTranscribed(done))
        assertTrue(recordings.file(done).exists())
    }
}
