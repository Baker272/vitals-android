package dev.baker272.vitals.audit

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.data.healthconnect.audit.AuditReportFormatter
import dev.baker272.vitals.data.healthconnect.audit.AuditResult
import dev.baker272.vitals.data.healthconnect.audit.AuditState
import dev.baker272.vitals.data.healthconnect.audit.HealthConnectAuditor
import dev.baker272.vitals.data.healthconnect.audit.auditCandidates
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * Debug-only screen for the W1 data availability audit. Lists what Health Connect holds and copies two reports to the
 * clipboard: a private one with exact counts and times, and an anonymized one for the public repository.
 * Also serves as the Health Connect permissions rationale in debug builds. Holds the Samsung Health Tier 2 audit too,
 * which only runs in a debug build made with the SDK and Tier 2 switched on.
 */
class AuditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val showRationale = intent?.action != android.content.Intent.ACTION_MAIN
        setContent {
            VitalsTheme {
                Surface(Modifier.fillMaxSize()) {
                    AuditScreen(auditor = remember { HealthConnectAuditor(applicationContext) }, showRationale = showRationale)
                }
            }
        }
    }
}

@Composable
private fun AuditScreen(auditor: HealthConnectAuditor, showRationale: Boolean) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AuditResult?>(null) }
    val requestPermissions =
        rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { }

    Column(
        modifier =
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Health Connect audit", style = MaterialTheme.typography.headlineSmall)
        if (showRationale) {
            Text(
                "Vitals reads your Health Connect data to show it on this phone. Nothing is sent anywhere. " +
                    "This debug audit only counts records and notes which app wrote them."
            )
        }
        Text("Health Connect: ${auditor.sdkStatus()}")
        Text(
            "1. Tap Grant read access and allow all. 2. Tap Run audit. 3. Copy the private report and paste it in the thread.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = { requestPermissions.launch(auditCandidates.map { it.permission }.toSet()) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Grant read access") }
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
        ) { Text("Run audit") }

        if (running) CircularProgressIndicator()

        result?.let { audit -> AuditResults(audit) }

        SamsungAuditSection()
    }
}

@Composable
private fun AuditResults(audit: AuditResult) {
    val context = LocalContext.current
    var copied by remember(audit) { mutableStateOf<String?>(null) }
    OutlinedButton(
        onClick = {
            copy(context, "Vitals audit (private)", AuditReportFormatter.privateReport(audit, ZoneId.systemDefault()))
            copied = "Private report copied"
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Copy private report") }
    OutlinedButton(
        onClick = {
            copy(context, "Vitals audit summary", AuditReportFormatter.anonymizedSummary(audit))
            copied = "Repo summary copied"
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Copy repo summary") }
    copied?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
    AuditList(audit)
}

@Composable
private fun AuditList(audit: AuditResult) {
    val withData = audit.entries.count { it.recordCount > 0 }
    Text("$withData of ${audit.entries.size} types have data in the last ${audit.windowDays} days")
    audit.entries.forEach { entry ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium)
                val state =
                    when (entry.state) {
                        AuditState.READ -> "${entry.recordCount} records"
                        AuditState.PERMISSION_DENIED -> "Permission not granted"
                        AuditState.FEATURE_UNAVAILABLE -> "Not supported on this phone"
                        AuditState.ERROR -> "Could not read (${entry.errorType})"
                    }
                Text(state)
                if (entry.originPackages.isNotEmpty()) {
                    Text(entry.originPackages.keys.sorted().joinToString(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Copies [text] and marks it sensitive so the system clipboard preview does not show it. */
internal fun copy(context: Context, label: String, text: String) {
    val clip = ClipData.newPlainText(label, text)
    clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
