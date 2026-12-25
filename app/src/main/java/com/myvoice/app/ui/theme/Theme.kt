package com.myvoice.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.myvoice.app.domain.NoteColor

private val LocalVoiceColors = staticCompositionLocalOf { LightVoiceColors }

/** Item kind and listening colours, next to `MaterialTheme.colorScheme`. */
val MaterialTheme.voice: VoiceColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVoiceColors.current

private val LocalAppearance = staticCompositionLocalOf { Appearance() }

/** The owner's choices that are neither a colour nor a text style. */
val MaterialTheme.appearance: Appearance
    @Composable
    @ReadOnlyComposable
    get() = LocalAppearance.current

/** What to put behind a note, which is nothing when the owner gave it no colour. */
val NoteColor?.fill: Color
    @Composable
    @ReadOnlyComposable
    get() = this?.fill(MaterialTheme.appearance.isDark) ?: Color.Unspecified

val NoteColor.swatch: Color
    @Composable
    @ReadOnlyComposable
    get() = swatch(MaterialTheme.appearance.isDark)

private val VoiceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    // The tall buttons at the bottom of a screen
    large = RoundedCornerShape(26.dp),
    // Bottom sheets
    extraLarge = RoundedCornerShape(36.dp),
)

/** The single entry point for the app's look. Screens read everything from [MaterialTheme]. */
@Composable
fun MyVoiceTheme(appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
    val dark = appearance.isDark
    val black = appearance.mode == ThemeMode.BLACK
    val palette = appearance.palette
    val textSize = appearance.textSize
    CompositionLocalProvider(
        LocalVoiceColors provides remember(dark, black, palette) { voiceColors(dark, black, palette) },
        LocalAppearance provides appearance,
    ) {
        MaterialTheme(
            colorScheme = remember(dark, black, palette) { colorScheme(dark, black, palette) },
            typography = remember(textSize) { typography(textSize.scale) },
            shapes = VoiceShapes,
            content = content,
        )
    }
}
