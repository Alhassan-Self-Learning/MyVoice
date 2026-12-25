package com.myvoice.app.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.myvoice.app.domain.NoteColor
import com.myvoice.app.ui.settings.AppearanceScreen
import com.myvoice.app.ui.theme.Appearance
import com.myvoice.app.ui.theme.AppearanceSettings
import com.myvoice.app.ui.theme.Palette
import com.myvoice.app.ui.theme.TextSize
import com.myvoice.app.ui.theme.ThemeMode
import com.myvoice.app.ui.theme.colorScheme
import com.myvoice.app.ui.theme.fill
import com.myvoice.app.ui.theme.setThemedContent
import com.myvoice.app.ui.theme.voiceColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppearanceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val preferences =
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", Context.MODE_PRIVATE)

    @Test
    fun `choices show at once and are remembered`() {
        val modes = mutableListOf<ThemeMode>()
        val settings = AppearanceSettings(preferences, modes::add)
        var background = Color.Unspecified
        var noteSize = 0f
        compose.activity.setThemedContent(settings) {
            background = MaterialTheme.colorScheme.background
            noteSize = MaterialTheme.typography.titleMedium.fontSize.value
            AppearanceScreen(settings, onBack = {})
        }
        compose.waitForIdle()
        val normalSize = noteSize

        listOf("Black", "Plum", "Largest", "Bold notes", "Outlines around notes and settings").forEach {
            compose.onNodeWithText(it).performScrollTo().performClick()
        }

        compose.onNodeWithText("Plum").assertIsSelected()
        assertEquals(Color.Black, background)
        assertEquals(normalSize * 1.3f, noteSize, 0.01f)
        assertEquals(listOf(ThemeMode.BLACK), modes)
        val chosen = Appearance(ThemeMode.BLACK, Palette.PLUM, TextSize.LARGEST, boldNotes = false, outlines = false)
        assertEquals(chosen, AppearanceSettings(preferences).state.value)
    }

    @Test
    fun `a choice this version does not know is ignored`() {
        preferences.edit().putString("palette", "NEON").apply()
        assertEquals(Appearance(), AppearanceSettings(preferences).state.value)
    }

    @Test
    fun `text is easy to read in every combination`() {
        for (palette in Palette.entries) for ((dark, black) in listOf(false to false, true to false, true to true)) {
            val colors = colorScheme(dark, black, palette)
            val voice = voiceColors(dark, black, palette)
            val pairs = listOf(
                colors.onSurface to colors.surface,
                colors.onSurfaceVariant to colors.surface,
                colors.onSurface to colors.surfaceContainerHigh,
                colors.onSurfaceVariant to colors.surfaceContainerHigh,
                colors.onPrimary to colors.primary,
                colors.onTertiary to colors.tertiary,
                colors.error to colors.surface,
                voice.reminder to colors.surface,
                voice.onListening to voice.listening,
                voice.onListeningAction to voice.listeningAction,
            ) + NoteColor.entries.map { it.fill(dark) }.flatMap {
                listOf(colors.onSurface to it, colors.onSurfaceVariant to it, voice.reminder to it)
            }
            pairs.forEachIndexed { index, (text, behind) ->
                val contrast = contrast(text, behind)
                assertTrue("$palette dark=$dark black=$black pair $index: $contrast", contrast >= 4.5f)
            }
        }
    }

    private fun contrast(one: Color, other: Color): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
