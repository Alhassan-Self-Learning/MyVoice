package com.myvoice.app.ui.theme

import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [BLACK] is [DARK] on pure black, for screens whose black pixels are off. */
enum class ThemeMode { SYSTEM, LIGHT, DARK, BLACK }

/**
 * The colour of everything that is not mango or the mark of an item. Each one is the petrol palette
 * with its hue turned and its strength changed, at the same brightness, so text stays as easy to read.
 */
enum class Palette(internal val turn: Float, internal val strength: Float) {
    PETROL(0f, 1f),
    MIDNIGHT(62f, 1.3f),
    PLUM(125f, 1.1f),
    FOREST(-60f, 1.1f),
    GRAPHITE(0f, 0.12f),
}

enum class TextSize(internal val scale: Float) { SMALL(0.88f), NORMAL(1f), LARGE(1.15f), LARGEST(1.3f) }

/** How the owner wants the app to look. The text size comes on top of the one set for the whole phone. */
data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val palette: Palette = Palette.PETROL,
    val textSize: TextSize = TextSize.NORMAL,
    val boldNotes: Boolean = true,
    /** Thin outlines that set notes and settings apart. */
    val outlines: Boolean = true,
) {
    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.BLACK -> true
        }
}

/** @param onModeChange tells the phone, so that the window is right before the app draws anything. */
class AppearanceSettings(private val preferences: SharedPreferences, private val onModeChange: (ThemeMode) -> Unit = {}) {
    private val _state = MutableStateFlow(
        Appearance().let { usual ->
            Appearance(
                mode = saved(MODE, usual.mode),
                palette = saved(PALETTE, usual.palette),
                textSize = saved(TEXT_SIZE, usual.textSize),
                boldNotes = preferences.getBoolean(BOLD_NOTES, usual.boldNotes),
                outlines = preferences.getBoolean(OUTLINES, usual.outlines),
            )
        },
    )
    val state = _state.asStateFlow()

    fun set(appearance: Appearance) {
        val before = _state.value
        preferences.edit {
            putString(MODE, appearance.mode.name)
            putString(PALETTE, appearance.palette.name)
            putString(TEXT_SIZE, appearance.textSize.name)
            putBoolean(BOLD_NOTES, appearance.boldNotes)
            putBoolean(OUTLINES, appearance.outlines)
        }
        _state.value = appearance
        if (appearance.mode != before.mode) onModeChange(appearance.mode)
    }

    private inline fun <reified T : Enum<T>> saved(key: String, usual: T): T {
        val name = preferences.getString(key, null)
        return enumValues<T>().find { it.name == name } ?: usual
    }

    private companion object {
        const val MODE = "mode"
        const val PALETTE = "palette"
        const val TEXT_SIZE = "text_size"
        const val BOLD_NOTES = "bold_notes"
        const val OUTLINES = "outlines"
    }
}
