package com.myvoice.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Mango is reserved for the microphone: the control that starts it and the screen while it listens. */
private val Mango = Color(0xFFFFA928)
private val MangoSoft = Color(0xFFFFC56C)
private val Petrol = Color(0xFF0B2F36)

/**
 * Material roles used by MyVoice:
 * - `primary`: main actions such as Copy and Done.
 * - `tertiary`: the microphone, and nothing else.
 * - `surfaceContainerHigh`: quiet buttons and selected filters.
 * - `onSurfaceVariant`: secondary text and copy icons.
 */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = Petrol,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE8E5),
    onPrimaryContainer = Petrol,
    inversePrimary = Color(0xFFE6F1EF),
    secondary = Color(0xFF456268),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE8E5),
    onSecondaryContainer = Petrol,
    tertiary = Mango,
    onTertiary = Petrol,
    tertiaryContainer = MangoSoft,
    onTertiaryContainer = Petrol,
    background = Color(0xFFEDF3F1),
    onBackground = Petrol,
    surface = Color(0xFFEDF3F1),
    onSurface = Petrol,
    surfaceVariant = Color(0xFFDDE8E5),
    onSurfaceVariant = Color(0xFF456268),
    surfaceTint = Color(0xFF456268),
    inverseSurface = Petrol,
    inverseOnSurface = Color(0xFFE6F1EF),
    error = Color(0xFFBF3526),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD4),
    onErrorContainer = Color(0xFF5C120A),
    outline = Color(0xFF6B878C),
    outlineVariant = Color(0xFFC3D3D0),
    scrim = Color.Black,
    surfaceBright = Color(0xFFF8FBFA),
    surfaceDim = Color(0xFFCFDCD9),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F9F8),
    surfaceContainer = Color(0xFFE6EEEC),
    surfaceContainerHigh = Color(0xFFDDE8E5),
    surfaceContainerHighest = Color(0xFFD3E0DD),
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFE6F1EF),
    onPrimary = Color(0xFF071F24),
    primaryContainer = Color(0xFF1A4048),
    onPrimaryContainer = Color(0xFFE6F1EF),
    inversePrimary = Petrol,
    secondary = Color(0xFFA3BCBF),
    onSecondary = Color(0xFF071F24),
    secondaryContainer = Color(0xFF1A4048),
    onSecondaryContainer = Color(0xFFE6F1EF),
    tertiary = Mango,
    onTertiary = Petrol,
    tertiaryContainer = Color(0xFF5A3A05),
    onTertiaryContainer = Color(0xFFFFE3B5),
    background = Color(0xFF071F24),
    onBackground = Color(0xFFE6F1EF),
    surface = Color(0xFF071F24),
    onSurface = Color(0xFFE6F1EF),
    surfaceVariant = Color(0xFF1A4048),
    onSurfaceVariant = Color(0xFFA3BCBF),
    surfaceTint = Color(0xFFA3BCBF),
    inverseSurface = Color(0xFFE6F1EF),
    inverseOnSurface = Color(0xFF071F24),
    error = Color(0xFFFF9484),
    onError = Color(0xFF4A0D06),
    errorContainer = Color(0xFF7A2114),
    onErrorContainer = Color(0xFFFFDAD4),
    outline = Color(0xFF7D979B),
    outlineVariant = Color(0xFF2C5059),
    scrim = Color.Black,
    surfaceBright = Color(0xFF23505A),
    surfaceDim = Color(0xFF071F24),
    surfaceContainerLowest = Color(0xFF04171B),
    surfaceContainerLow = Color(0xFF0B272D),
    surfaceContainer = Color(0xFF0F2E34),
    surfaceContainerHigh = Color(0xFF1A4048),
    surfaceContainerHighest = Color(0xFF224B54),
)

/** Colours Material has no role for. Read them with `MaterialTheme.voice`. */
@Immutable
data class VoiceColors(
    val task: Color,
    val reminder: Color,
    val idea: Color,
    val note: Color,
    val talk: Color,
    /** Background, text and line while the microphone is on. */
    val listening: Color,
    val onListening: Color,
    val listeningLine: Color,
    /** The Done button on the listening background. */
    val listeningAction: Color,
    val onListeningAction: Color,
    /** The quieter Pause button on the listening background. */
    val listeningQuiet: Color,
)

internal val LightVoiceColors = VoiceColors(
    task = Color(0xFF0A7567),
    reminder = Color(0xFFBF3526),
    idea = Color(0xFF87358C),
    note = Color(0xFF2459AD),
    talk = Color(0xFF456268),
    listening = Mango,
    onListening = Petrol,
    listeningLine = Petrol,
    listeningAction = Petrol,
    onListeningAction = Color.White,
    listeningQuiet = MangoSoft,
)

/** At night the screen stays dark while listening and only the line and Done turn mango. */
internal val DarkVoiceColors = VoiceColors(
    task = Color(0xFF5FD4BE),
    reminder = Color(0xFFFF9484),
    idea = Color(0xFFE3A3E8),
    note = Color(0xFF94BFFF),
    talk = Color(0xFFA3BCBF),
    listening = Petrol,
    onListening = Color(0xFFFFF3E0),
    listeningLine = Mango,
    listeningAction = Mango,
    onListeningAction = Petrol,
    listeningQuiet = Color(0xFF1A4048),
)
