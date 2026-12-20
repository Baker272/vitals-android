package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val BarHeight = 56.dp

/**
 * Height of the top app bar that floats over a pushed screen, zero elsewhere. Scrolling content adds it as top padding
 * inside its scroll container so the first item starts below the bar and then scrolls up underneath it.
 */
val LocalGlassTopInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/** Top padding that keeps content clear of the floating top app bar. Apply it inside the scroll container. */
@Composable
fun Modifier.glassTopPadding(): Modifier = padding(top = LocalGlassTopInset.current)

/** The bar height as a plain [Dp], for `contentPadding` values. */
@Composable
fun glassTopInset(): Dp = LocalGlassTopInset.current

/**
 * Shared frame for every pushed screen: a top app bar with a back arrow and an optional [title], frosted over the content
 * that scrolls beneath it. Content must apply [glassTopPadding] (or [glassTopInset]) inside its scroll container. The bar
 * falls back to a solid surface when [rememberGlassEnabled] is false.
 */
@Composable
fun PushedScreenScaffold(onBack: () -> Unit, modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    val glass = rememberGlassEnabled()
    val haze = rememberHazeState()
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalGlassTopInset provides BarHeight) {
            Box(Modifier.fillMaxSize().then(if (glass) Modifier.hazeSource(haze) else Modifier)) { content() }
        }
        val barBackground = if (glass) Modifier.glassBackground(haze) else Modifier.background(MaterialTheme.colorScheme.surface)
        Row(
            Modifier.fillMaxWidth().height(BarHeight).then(barBackground).padding(horizontal = VitalsTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(VitalsTheme.spacing.minTouchTarget)) {
                Icon(BackArrow, contentDescription = stringResource(R.string.ds_back))
            }
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = VitalsTheme.spacing.xs).semantics { heading() }
                )
            }
        }
    }
}

private val BackArrow: ImageVector = ImageVector.Builder(
    name = "Back",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = true
).addPath(
    pathData = addPathNodes("M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z"),
    fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Black)
).build()
