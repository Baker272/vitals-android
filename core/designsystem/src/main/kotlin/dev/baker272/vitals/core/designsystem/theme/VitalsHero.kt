package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush

/** The gradient behind a hero card. Text on it uses [VitalsExtendedColors.onHero]. */
@Composable
fun heroBrush(): Brush = Brush.linearGradient(VitalsTheme.colors.hero)
