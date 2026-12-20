package dev.baker272.vitals.audit

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.data.samsunghealth.audit.SamsungAuditReportFormatter
import dev.baker272.vitals.data.samsunghealth.audit.SamsungAuditResult
import dev.baker272.vitals.data.samsunghealth.audit.SamsungAuditState
import dev.baker272.vitals.data.samsunghealth.audit.SamsungHealthAuditor
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * Debug-only Samsung Health Tier 2 audit (W9). Shown under the Health Connect audit. When the build has no SDK or Tier 2
 * is switched off, it says so and never reaches Samsung Health.
 */
@Composable
internal fun SamsungAuditSection() {
    val context = LocalContext.current
    val auditor = remember { SamsungHealthAuditor(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var availability by remember { mutableStateOf("checking") }
    var granted by remember { mutableStateOf<Int?>(null) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SamsungAuditResult?>(null) }
    LaunchedEffect(auditor) { availability = auditor.availability() }

    HorizontalDivider()
    Text("Samsung Health audit", style = MaterialTheme.typography.headlineSmall)
    Text("Samsung Health: $availability")
    if (!auditor.inBuild) return

    Text(
        "1. Tap Grant Samsung read access and allow all. 2. Tap Run Samsung audit. " +
            "3. Copy the private report and paste it in the thread.",
        style = MaterialTheme.typography.bodyMedium
    )
    Button(
        onClick = {
            val activity = context as? Activity ?: return@Button
            scope.launch {
                granted = runCatching { auditor.requestReadAccess(activity) }.getOrNull()
                availability = auditor.availability()
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Grant Samsung read access") }
    granted?.let { Text("$it types allowed", style = MaterialTheme.typography.labelLarge) }
    Button(
        onClick = {
            running = true
            scope.launch {
                result = auditor.run()
                running = false
            }
        },
        enabled = !running,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Run Samsung audit") }

    if (running) CircularProgressIndicator()

    result?.let { audit -> SamsungAuditResults(audit) }
}

@Composable
private fun SamsungAuditResults(audit: SamsungAuditResult) {
    val context = LocalContext.current
    var copied by remember(audit) { mutableStateOf<String?>(null) }
    OutlinedButton(
        onClick = {
            copy(
                context,
                "Vitals Samsung audit (private)",
                SamsungAuditReportFormatter.privateReport(audit, ZoneId.systemDefault())
            )
            copied = "Private Samsung report copied"
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Copy private Samsung report") }
    OutlinedButton(
        onClick = {
            copy(context, "Vitals Samsung audit summary", SamsungAuditReportFormatter.anonymizedSummary(audit))
            copied = "Samsung repo summary copied"
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Copy Samsung repo summary") }
    copied?.let { Text(it, style = MaterialTheme.typography.labelLarge) }

    val withData = audit.entries.count { it.recordCount > 0 }
    Text("$withData of ${audit.entries.size} types have data in the last ${audit.windowDays} days")
    audit.entries.forEach { entry ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium)
                val unit = if (entry.aggregateOnly) "days with a total" else "data points"
                val state =
                    when (entry.state) {
                        SamsungAuditState.READ -> "${entry.recordCount} $unit"
                        SamsungAuditState.PERMISSION_DENIED -> "Permission not granted"
                        SamsungAuditState.ERROR -> "Could not read (${entry.errorType})"
                    }
                Text(state)
                if (entry.writerApps.isNotEmpty()) {
                    Text(entry.writerApps.keys.sorted().joinToString(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
