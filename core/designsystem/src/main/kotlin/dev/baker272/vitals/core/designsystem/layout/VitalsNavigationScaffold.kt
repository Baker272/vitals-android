package dev.baker272.vitals.core.designsystem.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Top-level navigation: a bottom bar in compact width (cover display) and a rail otherwise (unfolded).
 * The content slot is the same composable in both, so state inside it survives a fold or unfold.
 */
@Composable
fun VitalsNavigationScaffold(
    items: List<VitalsNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (isExpandedWidth()) {
        Row(modifier.fillMaxSize()) {
            NavigationRail {
                items.forEachIndexed { index, item ->
                    NavigationRailItem(
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) }
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) { content() }
        }
    } else if (rememberGlassEnabled()) {
        GlassBottomBar(items, selectedIndex, onSelect, modifier, content)
    } else {
        Column(modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            BottomBar(items, selectedIndex, onSelect)
        }
    }
}

/** Compact layout where the bar floats over the content and frosts whatever scrolls under it. */
@Composable
private fun GlassBottomBar(
    items: List<VitalsNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    val hazeState = rememberHazeState()
    val density = LocalDensity.current
    var barHeight by remember { mutableStateOf(0.dp) }
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
            CompositionLocalProvider(LocalGlassBarHeight provides barHeight) { content() }
        }
        BottomBar(
            items,
            selectedIndex,
            onSelect,
            Modifier.align(Alignment.BottomCenter).onSizeChanged {
                barHeight = with(density) { it.height.toDp() }
            }.glassBackground(hazeState),
            containerColor = Color.Transparent
        )
    }
}

@Composable
private fun BottomBar(
    items: List<VitalsNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = NavigationBarDefaults.containerColor
) {
    NavigationBar(modifier, containerColor = containerColor) {
        items.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(item.label) }
            )
        }
    }
}
