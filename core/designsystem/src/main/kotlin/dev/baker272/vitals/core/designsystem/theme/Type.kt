package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.baker272.vitals.core.designsystem.R

/** Display face for headings and numerals. Bundled variable font, SIL OFL, see docs/licenses. */
val DisplayFontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map { weight ->
        Font(
            R.font.fraunces,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

/** Body face. Bundled variable font, SIL OFL, see docs/licenses. */
val BodyFontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            R.font.nunito_sans,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = BodyFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private fun display(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = DisplayFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

/** Type scale. Numerals use [displayLarge] to [headlineMedium], which are the serif styles. */
internal val VitalsTypography = Typography(
    displayLarge = display(64, 68, FontWeight.Normal),
    displayMedium = display(44, 50, FontWeight.Normal),
    displaySmall = display(34, 40, FontWeight.Normal),
    headlineLarge = display(28, 34),
    headlineMedium = display(24, 30),
    headlineSmall = display(20, 26),
    titleLarge = display(22, 28),
    titleMedium = body(16, 24, FontWeight.SemiBold),
    titleSmall = body(14, 20, FontWeight.SemiBold),
    bodyLarge = body(16, 24),
    bodyMedium = body(14, 20),
    bodySmall = body(12, 16),
    labelLarge = body(14, 20, FontWeight.SemiBold),
    labelMedium = body(12, 16, FontWeight.SemiBold),
    labelSmall = body(11, 16, FontWeight.SemiBold)
)
