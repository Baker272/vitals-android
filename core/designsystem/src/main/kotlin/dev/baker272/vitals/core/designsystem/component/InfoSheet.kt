package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val MinButtonHeight = 48.dp

/**
 * The bottom sheet behind every "?" bubble. It dismisses by swiping down, by the scrim, by the Close button and by the system
 * back gesture, which previews the sheet sliding away. Long content scrolls inside the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        BlurBehindDialog()
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(
                horizontal = VitalsTheme.spacing.xl
            ).padding(bottom = VitalsTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.md)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.lg),
                content = content
            )
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = MinButtonHeight)) {
                Text(stringResource(R.string.ds_info_close))
            }
        }
    }
}
