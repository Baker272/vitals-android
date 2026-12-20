@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.samsunghealth.audit

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Test

class SamsungAuditReportFormatterTest {
    private val result =
        SamsungAuditResult(
            availability = "available",
            windowDays = 30,
            ranAt = Instant.parse("2030-01-15T12:00:00Z"),
            entries =
                listOf(
                    SamsungAuditEntry(
                        name = "Heart rate",
                        state = SamsungAuditState.READ,
                        recordCount = 4321,
                        newest = Instant.parse("2030-01-15T11:59:00Z"),
                        writerApps = mapOf(
                            "com.samsung.android.wear.shealth" to 4000,
                            "com.example.strapapp" to 321
                        ),
                        deviceTypes = mapOf("WATCH" to 4000, "ACCESSORY" to 321),
                        fieldPresence = mapOf("heartRate" to 4321, "seriesData" to 12),
                        detailCounts = mapOf("series samples" to 98765)
                    ),
                    SamsungAuditEntry("Energy score", SamsungAuditState.READ, recordCount = 7),
                    SamsungAuditEntry("Steps (daily total)", SamsungAuditState.READ, aggregateOnly = true, recordCount = 30),
                    SamsungAuditEntry("Blood pressure", SamsungAuditState.PERMISSION_DENIED),
                    SamsungAuditEntry("Body temperature", SamsungAuditState.ERROR, errorType = "HealthDataException"),
                    SamsungAuditEntry("Floors climbed", SamsungAuditState.READ)
                )
        )

    @Test
    fun bucketsMatchThePublicRepositoryRules() {
        assertThat(SamsungAuditReportFormatter.bucket(0)).isEqualTo("0")
        assertThat(SamsungAuditReportFormatter.bucket(10)).isEqualTo("1 to 10")
        assertThat(SamsungAuditReportFormatter.bucket(11)).isEqualTo("11 to 100")
        assertThat(SamsungAuditReportFormatter.bucket(101)).isEqualTo("over 100")
    }

    @Test
    fun summaryHasNoExactCountsTimesDevicesOrUnknownApps() {
        val summary = SamsungAuditReportFormatter.anonymizedSummary(result)

        assertThat(summary).contains("| Heart rate | yes | com.samsung.android.wear.shealth, other app | over 100 |")
        assertThat(summary).contains("| Energy score | yes | none | 1 to 10 |")
        assertThat(summary).contains("| Steps (daily total) | yes | aggregate | 11 to 100 days |")
        assertThat(summary).contains("| Blood pressure | permission not granted | none | 0 |")
        assertThat(summary).contains("| Floors climbed | no | none | 0 |")
        listOf("4321", "4000", "321", "2030", "11:59", "strapapp", "WATCH", "ACCESSORY", "98765", "HealthDataException")
            .forEach { assertThat(summary).doesNotContain(it) }
    }

    @Test
    fun privateReportHasShapesButOnlyDeviceTypes() {
        val report = SamsungAuditReportFormatter.privateReport(result, ZoneOffset.UTC)

        assertThat(report).contains("| Heart rate | read | 4321 | Tue 15 Jan 2030, 11:59 |")
        assertThat(report).contains("WATCH (4000), ACCESSORY (321)")
        assertThat(report).contains("- Fields set (data points with field / 4321): heartRate (4321), seriesData (12)")
        assertThat(report).contains("- Error: HealthDataException")
        assertThat(report).contains("| Steps (daily total) | read | 30 days |")
    }
}
