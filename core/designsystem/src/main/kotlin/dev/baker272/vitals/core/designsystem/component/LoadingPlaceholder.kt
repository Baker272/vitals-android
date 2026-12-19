package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R

/** Static block shown while cached data loads. No animation, so it is calm and honours reduced motion. */
@Composable
fun LoadingPlaceholder(modifier: Modifier = Modifier, height: Dp = 96.dp) {
    val description = stringResource(R.string.ds_loading)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.large)
            .semantics { contentDescription = description }
    )
}
