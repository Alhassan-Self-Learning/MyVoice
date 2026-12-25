package com.myvoice.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.myvoice.app.R

/** Zain draws Arabic and Latin as one design, so mixed sentences keep one voice. */
val Zain = FontFamily(
    Font(R.font.zain_regular, FontWeight.Normal),
    Font(R.font.zain_bold, FontWeight.Bold),
    Font(R.font.zain_extrabold, FontWeight.ExtraBold),
)

// Zain runs small for its size, so these are a step larger than the Material defaults.
// Line heights leave room for Arabic marks above and below the letters.
internal fun typography(scale: Float): Typography {
    fun zain(size: Int, line: Int, weight: FontWeight) = TextStyle(
        fontFamily = Zain,
        fontWeight = weight,
        fontSize = size.sp * scale,
        lineHeight = line.sp * scale,
    )
    return Typography(
        displayLarge = zain(56, 64, FontWeight.ExtraBold),
        displayMedium = zain(50, 57, FontWeight.ExtraBold),
        // Screen titles
        displaySmall = zain(44, 50, FontWeight.ExtraBold),
        // The title of one item
        headlineLarge = zain(38, 44, FontWeight.ExtraBold),
        // Live words while listening; the newest words are ExtraBold
        headlineMedium = zain(31, 38, FontWeight.Normal),
        headlineSmall = zain(26, 33, FontWeight.ExtraBold),
        // Section headings
        titleLarge = zain(24, 32, FontWeight.ExtraBold),
        // Item text in the feed
        titleMedium = zain(20, 26, FontWeight.Bold),
        titleSmall = zain(18, 24, FontWeight.Bold),
        bodyLarge = zain(20, 29, FontWeight.Normal),
        bodyMedium = zain(17, 23, FontWeight.Normal),
        bodySmall = zain(16, 21, FontWeight.Normal),
        // Buttons
        labelLarge = zain(18, 24, FontWeight.Bold),
        labelMedium = zain(17, 22, FontWeight.Bold),
        labelSmall = zain(15, 20, FontWeight.Bold),
    )
}
