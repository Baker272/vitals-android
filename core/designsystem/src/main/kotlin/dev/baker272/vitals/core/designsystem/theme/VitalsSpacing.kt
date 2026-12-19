package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing tokens on a 4 dp grid. */
@Immutable
data class VitalsSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    /** Minimum size of any tappable target. */
    val minTouchTarget: Dp = 48.dp
)

internal val LocalVitalsSpacing = staticCompositionLocalOf { VitalsSpacing() }
