package dev.baker272.vitals.data.healthconnect.audit

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Why a record type could not be read, or [READ] when it was. */
enum class AuditState {
    READ,
    PERMISSION_DENIED,
    FEATURE_UNAVAILABLE,
    ERROR
}

/**
 * What the audit learned about one record type. Holds counts, times, packages and field names only, never a reading.
 *
 * @property fieldPresence for each record property name, how many of the read records had it set.
 * @property detailCounts type-specific counts, such as series samples or route results, keyed by a short label.
 */
data class AuditEntry(
    val name: String,
    val permission: String,
    val state: AuditState,
    val recordCount: Int = 0,
    val newest: Instant? = null,
    val originPackages: Map<String, Int> = emptyMap(),
    val recordingMethods: Map<String, Int> = emptyMap(),
    val deviceTypes: Map<String, Int> = emptyMap(),
    val fieldPresence: Map<String, Int> = emptyMap(),
    val detailCounts: Map<String, Int> = emptyMap(),
    val errorType: String? = null
)

/** The full audit run. */
data class AuditResult(
    val sdkStatus: String,
    val windowDays: Int,
    val ranAt: Instant,
    val features: Map<String, Boolean>,
    val entries: List<AuditEntry>
)

/** Turns an [AuditResult] into the private report and the anonymized public summary. */
object AuditReportFormatter {
    private const val SMALL_BUCKET_MAX = 10
    private const val MEDIUM_BUCKET_MAX = 100

    /** Label for any writer outside [knownPackages] in the public summary. */
    const val OTHER_APP = "other app"

    /**
     * Writers that may be named in the public summary. Any other package could reveal which health apps the owner uses,
     * so it is generalized to [OTHER_APP] (W8 review, 2026-12-12).
     */
    val knownPackages: Set<String> =
        setOf(
            "com.sec.android.app.shealth", // Samsung Health
            "com.withings.wiscale2", // Withings
            "com.google.android.apps.healthdata", // Health Connect app
            "com.android.healthconnect.controller", // Health Connect system module
            "dev.baker272.vitals", // this app
            "dev.baker272.vitals.debug" // this app, debug build
        )

    /** Count buckets allowed in the public repository (AGENTS.md section 10). */
    fun bucket(count: Int): String = when {
        count <= 0 -> "0"
        count <= SMALL_BUCKET_MAX -> "1 to 10"
        count <= MEDIUM_BUCKET_MAX -> "11 to 100"
        else -> "over 100"
    }

    /**
     * Full report for the private project files: exact counts, newest record time and field shapes. Contains no readings.
     */
    fun privateReport(result: AuditResult, zone: ZoneId): String = buildString {
        val time = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm").withZone(zone)
        appendLine("# Health Connect audit (private)")
        appendLine()
        appendLine("- Ran: ${time.format(result.ranAt)}")
        appendLine("- SDK status: ${result.sdkStatus}")
        appendLine("- Window: last ${result.windowDays} days")
        result.features.forEach { (feature, available) ->
            appendLine("- Feature $feature: ${if (available) "available" else "unavailable"}")
        }
        appendLine()
        appendLine("| Type | State | Records | Newest | Writers |")
        appendLine("|---|---|---|---|---|")
        result.entries.forEach { e ->
            val newest = e.newest?.let(time::format) ?: "none"
            appendLine("| ${e.name} | ${e.state.label()} | ${e.recordCount} | $newest | ${e.originPackages.inline()} |")
        }
        appendLine()
        appendLine("## Detail per type with data")
        result.entries.filter { it.recordCount > 0 || it.errorType != null }.forEach { e ->
            appendLine()
            appendLine("### ${e.name}")
            appendLine("- Permission: `${e.permission}`")
            if (e.errorType != null) appendLine("- Error: ${e.errorType}")
            if (e.recordingMethods.isNotEmpty()) appendLine("- Recording methods: ${e.recordingMethods.inline()}")
            if (e.deviceTypes.isNotEmpty()) appendLine("- Device types: ${e.deviceTypes.inline()}")
            if (e.fieldPresence.isNotEmpty()) {
                appendLine(
                    "- Fields set (records with field / ${e.recordCount}): ${e.fieldPresence.inline()}"
                )
            }
            if (e.detailCounts.isNotEmpty()) appendLine("- Details: ${e.detailCounts.inline()}")
        }
    }

    /**
     * Anonymized summary safe for the public repository: type, present or absent, known writing packages and a bucketed count.
     * No timestamps, no exact counts, no device details.
     */
    fun anonymizedSummary(result: AuditResult): String = buildString {
        appendLine("| Type | Present | Writing packages | Records in window |")
        appendLine("|---|---|---|---|")
        result.entries.forEach { e ->
            val present = if (e.recordCount > 0) {
                "yes"
            } else if (e.state == AuditState.READ) {
                "no"
            } else {
                e.state.label()
            }
            val packages =
                e.originPackages.keys
                    .map { if (it in knownPackages) it else OTHER_APP }
                    .distinct()
                    .sorted()
                    .joinToString(", ")
                    .ifEmpty { "none" }
            appendLine("| ${e.name} | $present | $packages | ${bucket(e.recordCount)} |")
        }
    }

    private fun AuditState.label(): String = when (this) {
        AuditState.READ -> "read"
        AuditState.PERMISSION_DENIED -> "permission not granted"
        AuditState.FEATURE_UNAVAILABLE -> "feature unavailable"
        AuditState.ERROR -> "error"
    }

    private fun Map<String, Int>.inline(): String =
        entries.sortedByDescending { it.value }.joinToString(", ") { "${it.key} (${it.value})" }.ifEmpty { "none" }
}
