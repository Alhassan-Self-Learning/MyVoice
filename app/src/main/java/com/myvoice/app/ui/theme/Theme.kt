package com.myvoice.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LocalVoiceColors = staticCompositionLocalOf { LightVoiceColors }

/** Item kind and listening colours, next to `MaterialTheme.colorScheme`. */
val MaterialTheme.voice: VoiceColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVoiceColors.current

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
fun MyVoiceTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalVoiceColors provides if (darkTheme) DarkVoiceColors else LightVoiceColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = MyVoiceTypography,
            shapes = VoiceShapes,
            content = content,
        )
    }
}
