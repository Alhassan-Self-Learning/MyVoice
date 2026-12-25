package com.myvoice.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.myvoice.app.domain.NoteColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
private val LightColors: ColorScheme = lightColorScheme(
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

private val DarkColors: ColorScheme = darkColorScheme(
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
private val DarkVoiceColors = VoiceColors(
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

internal fun colorScheme(dark: Boolean, black: Boolean, palette: Palette): ColorScheme {
    val colors = (if (dark) DarkColors else LightColors).tinted(palette)
    if (!black) return colors
    return colors.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
    )
}

internal fun voiceColors(dark: Boolean, black: Boolean, palette: Palette): VoiceColors {
    val colors = (if (dark) DarkVoiceColors else LightVoiceColors).tinted(palette)
    return if (black) colors.copy(listening = Color.Black) else colors
}

/** The colour that stands for a palette where the owner chooses one. */
internal val Palette.swatch: Color get() = tint(Color(0xFF2F6E7B))

private fun ColorScheme.tinted(palette: Palette) = if (palette == Palette.PETROL) this else copy(
    primary = palette.tint(primary),
    onPrimary = palette.tint(onPrimary),
    primaryContainer = palette.tint(primaryContainer),
    onPrimaryContainer = palette.tint(onPrimaryContainer),
    inversePrimary = palette.tint(inversePrimary),
    secondary = palette.tint(secondary),
    onSecondary = palette.tint(onSecondary),
    secondaryContainer = palette.tint(secondaryContainer),
    onSecondaryContainer = palette.tint(onSecondaryContainer),
    onTertiary = palette.tint(onTertiary),
    background = palette.tint(background),
    onBackground = palette.tint(onBackground),
    surface = palette.tint(surface),
    onSurface = palette.tint(onSurface),
    surfaceVariant = palette.tint(surfaceVariant),
    onSurfaceVariant = palette.tint(onSurfaceVariant),
    surfaceTint = palette.tint(surfaceTint),
    inverseSurface = palette.tint(inverseSurface),
    inverseOnSurface = palette.tint(inverseOnSurface),
    outline = palette.tint(outline),
    outlineVariant = palette.tint(outlineVariant),
    surfaceBright = palette.tint(surfaceBright),
    surfaceDim = palette.tint(surfaceDim),
    surfaceContainerLowest = palette.tint(surfaceContainerLowest),
    surfaceContainerLow = palette.tint(surfaceContainerLow),
    surfaceContainer = palette.tint(surfaceContainer),
    surfaceContainerHigh = palette.tint(surfaceContainerHigh),
    surfaceContainerHighest = palette.tint(surfaceContainerHighest),
)

private fun VoiceColors.tinted(palette: Palette) = if (palette == Palette.PETROL) this else copy(
    talk = palette.tint(talk),
    listening = palette.tint(listening),
    onListening = palette.tint(onListening),
    listeningLine = palette.tint(listeningLine),
    listeningAction = palette.tint(listeningAction),
    onListeningAction = palette.tint(onListeningAction),
    listeningQuiet = palette.tint(listeningQuiet),
)

/** The colours around the microphone are the same in every palette. */
private val Fixed = setOf(Mango, MangoSoft, Color(0xFFFFF3E0))

/** Where each colour of a note lies on the colour wheel, in degrees. */
private val NoteColor.hue: Float
    get() = when (this) {
        NoteColor.ROSE -> 12f
        NoteColor.YELLOW -> 100f
        NoteColor.GREEN -> 148f
        NoteColor.TEAL -> 200f
        NoteColor.BLUE -> 258f
        NoteColor.VIOLET -> 308f
    }

/** Behind the text of a note. Soft, so that the text and the marks stay as easy to read as without it. */
internal fun NoteColor.fill(dark: Boolean): Color = if (dark) oklab(0.32f, 0.05f, hue) else oklab(0.935f, 0.04f, hue)

/** Stands for the colour where the owner chooses one. */
internal fun NoteColor.swatch(dark: Boolean): Color = if (dark) oklab(0.55f, 0.11f, hue) else oklab(0.8f, 0.1f, hue)

private fun oklab(light: Float, strength: Float, hue: Float): Color {
    val angle = hue * PI.toFloat() / 180
    return Color(light, strength * cos(angle), strength * sin(angle), colorSpace = ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

private fun Palette.tint(color: Color): Color {
    if (color in Fixed) return color
    // In Oklab the first number is how bright a colour looks, and the other two are its hue and strength.
    val (light, a, b) = color.convert(ColorSpaces.Oklab)
    val angle = turn * PI.toFloat() / 180
    return Color(
        red = light,
        green = (a * cos(angle) - b * sin(angle)) * strength,
        blue = (a * sin(angle) + b * cos(angle)) * strength,
        colorSpace = ColorSpaces.Oklab,
    ).convert(ColorSpaces.Srgb)
}
