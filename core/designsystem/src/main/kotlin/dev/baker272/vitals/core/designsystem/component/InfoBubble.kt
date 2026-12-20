package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * The "?" button every number carries. Opens a dialog with [content]. The tap target is 48 dp while the drawn
 * circle stays small. Open state survives rotation and fold.
 */
@Composable
fun InfoBubble(content: InfoContent, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.ds_info_button, content.title)
    Box(
        modifier
            .sizeIn(minWidth = VitalsTheme.spacing.minTouchTarget, minHeight = VitalsTheme.spacing.minTouchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button) { open = true }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(28.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            Text("?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(content.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    BlurBehindDialog()
                    InfoSection(stringResource(R.string.ds_info_what), content.what)
                    InfoSection(stringResource(R.string.ds_info_source), content.source)
                    InfoSection(stringResource(R.string.ds_info_how), content.how)
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.ds_info_close)) } }
        )
    }
}

@Composable
private fun InfoSection(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(heading, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
