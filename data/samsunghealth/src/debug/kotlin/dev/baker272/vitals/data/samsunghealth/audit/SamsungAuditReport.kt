package dev.baker272.vitals.data.samsunghealth.audit

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Why a Samsung Health data type could not be read, or [READ] when it was. */
enum class SamsungAuditState {
    READ,
    PERMISSION_DENIED,
    ERROR
}

/**
 * What the Tier 2 audit learned about one Samsung Health data type. Holds counts, times, writing app ids, device types
 * and field names only, never a reading. Device names, models, ids and seeds are never kept (W8 condition A2).
 *
 * @property recordCount data points read, or for aggregate-only types the number of days with a total.
 * @property fieldPresence for each SDK field name, how many of the read data points had it set.
 * @property detailCounts type-specific counts, such as sleep stages or exercise sessions, keyed by a short label.
 */
data class SamsungAuditEntry(
    val name: String,
    val state: SamsungAuditState,
    val aggregateOnly: Boolean = false,
    val recordCount: Int = 0,
    val newest: Instant? = null,
    val writerApps: Map<String, Int> = emptyMap(),
    val deviceTypes: Map<String, Int> = emptyMap(),
    val fieldPresence: Map<String, Int> = emptyMap(),
    val detailCounts: Map<String, Int> = emptyMap(),
    val errorType: String? = null
)

/** The full Tier 2 audit run. [availability] is a short label such as "available" or "not installed". */
data class SamsungAuditResult(val availability: String, val windowDays: Int, val ranAt: Instant, val entries: List<SamsungAuditEntry>)

/** Turns a [SamsungAuditResult] into the private report and the anonymized public summary. */
object SamsungAuditReportFormatter {
    private const val SMALL_BUCKET_MAX = 10
    private const val MEDIUM_BUCKET_MAX = 100

    /** Label for any writer outside [knownApps] in the public summary. */
    const val OTHER_APP = "other app"

    /**
     * Writers that may be named in the public summary. Any other app id could reveal which apps the owner uses, so it
     * is generalized to [OTHER_APP], as in the Health Connect audit (W8 review, 2026-12-12).
     */
    val knownApps: Set<String> =
        setOf(
            "com.sec.android.app.shealth", // Samsung Health on the phone
            "com.samsung.android.wear.shealth", // Samsung Health on the watch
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
     * Full report for the private project files: exact counts, newest data time, writers, device types and field
     * shapes. Contains no readings and no device names, models or ids.
     */
    fun privateReport(result: SamsungAuditResult, zone: ZoneId): String = buildString {
        val time = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm").withZone(zone)
        appendLine("# Samsung Health Tier 2 audit (private)")
        appendLine()
        appendLine("- Ran: ${time.format(result.ranAt)}")
        appendLine("- Samsung Health: ${result.availability}")
        appendLine("- Window: last ${result.windowDays} days")
        appendLine()
        appendLine("| Type | State | Data points | Newest | Writers | Device types |")
        appendLine("|---|---|---|---|---|---|")
        result.entries.forEach { e ->
            val newest = e.newest?.let(time::format) ?: "none"
            appendLine(
                "| ${e.name} | ${e.state.label()} | ${e.countLabel()} | $newest | ${e.writerApps.inline()} | " +
                    "${e.deviceTypes.inline()} |"
            )
        }
        appendLine()
        appendLine("## Detail per type with data")
        result.entries.filter { it.recordCount > 0 || it.errorType != null }.forEach { e ->
            appendLine()
            appendLine("### ${e.name}")
            if (e.errorType != null) appendLine("- Error: ${e.errorType}")
            if (e.fieldPresence.isNotEmpty()) {
                appendLine("- Fields set (data points with field / ${e.recordCount}): ${e.fieldPresence.inline()}")
            }
            if (e.detailCounts.isNotEmpty()) appendLine("- Details: ${e.detailCounts.inline()}")
        }
    }

    /**
     * Anonymized summary safe for the public repository: type, present or absent, known writers and a bucketed count.
     * No timestamps, no exact counts, no device details.
     */
    fun anonymizedSummary(result: SamsungAuditResult): String = buildString {
        appendLine("| Type | Present | Writers | Data points in window |")
        appendLine("|---|---|---|---|")
        result.entries.forEach { e ->
            val present = when {
                e.recordCount > 0 -> "yes"
                e.state == SamsungAuditState.READ -> "no"
                else -> e.state.label()
            }
            val writers =
                e.writerApps.keys
                    .map { if (it in knownApps) it else OTHER_APP }
                    .distinct()
                    .sorted()
                    .joinToString(", ")
                    .ifEmpty { if (e.aggregateOnly && e.recordCount > 0) "aggregate" else "none" }
            val count = if (e.aggregateOnly) "${bucket(e.recordCount)} days" else bucket(e.recordCount)
            appendLine("| ${e.name} | $present | $writers | $count |")
        }
    }

    private fun SamsungAuditEntry.countLabel(): String = if (aggregateOnly) "$recordCount days" else "$recordCount"

    private fun SamsungAuditState.label(): String = when (this) {
        SamsungAuditState.READ -> "read"
        SamsungAuditState.PERMISSION_DENIED -> "permission not granted"
        SamsungAuditState.ERROR -> "error"
    }

    private fun Map<String, Int>.inline(): String =
        entries.sortedByDescending { it.value }.joinToString(", ") { "${it.key} (${it.value})" }.ifEmpty { "none" }
}
