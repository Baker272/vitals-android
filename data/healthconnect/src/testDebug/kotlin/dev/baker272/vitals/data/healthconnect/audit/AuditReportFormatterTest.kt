@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.healthconnect.audit

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Test

class AuditReportFormatterTest {
    private val ranAt = Instant.parse("2030-01-15T12:00:00Z")
    private val result =
        AuditResult(
            sdkStatus = "available",
            windowDays = 30,
            ranAt = ranAt,
            features = mapOf("skin temperature" to true),
            entries =
                listOf(
                    AuditEntry(
                        name = "Steps",
                        permission = "android.permission.health.READ_STEPS",
                        state = AuditState.READ,
                        recordCount = 4321,
                        newest = Instant.parse("2030-01-15T11:59:00Z"),
                        originPackages = mapOf(
                            "com.sec.android.app.shealth" to 4000,
                            "com.example.phoneapp" to 300,
                            "com.example.otherapp" to 21
                        ),
                        deviceTypes = mapOf("watch" to 4000, "phone" to 321)
                    ),
                    AuditEntry("Weight", "android.permission.health.READ_WEIGHT", AuditState.READ, recordCount = 7),
                    AuditEntry("Vo2Max", "android.permission.health.READ_VO2_MAX", AuditState.PERMISSION_DENIED),
                    AuditEntry("Height", "android.permission.health.READ_HEIGHT", AuditState.READ)
                )
        )

    @Test
    fun bucketsMatchThePublicRepositoryRules() {
        assertThat(AuditReportFormatter.bucket(0)).isEqualTo("0")
        assertThat(AuditReportFormatter.bucket(1)).isEqualTo("1 to 10")
        assertThat(AuditReportFormatter.bucket(10)).isEqualTo("1 to 10")
        assertThat(AuditReportFormatter.bucket(11)).isEqualTo("11 to 100")
        assertThat(AuditReportFormatter.bucket(100)).isEqualTo("11 to 100")
        assertThat(AuditReportFormatter.bucket(101)).isEqualTo("over 100")
    }

    @Test
    fun anonymizedSummaryHasNoExactCountsTimesOrDevices() {
        val summary = AuditReportFormatter.anonymizedSummary(result)

        assertThat(summary).contains("| Steps | yes | com.sec.android.app.shealth, other app | over 100 |")
        assertThat(summary).contains("| Weight | yes | none | 1 to 10 |")
        assertThat(summary).contains("| Vo2Max | permission not granted | none | 0 |")
        assertThat(summary).contains("| Height | no | none | 0 |")
        assertThat(summary).doesNotContain("4321")
        assertThat(summary).doesNotContain("2030")
        assertThat(summary).doesNotContain("watch |")
    }

    @Test
    fun anonymizedSummaryGeneralizesUnknownWriterPackages() {
        val summary = AuditReportFormatter.anonymizedSummary(result)

        assertThat(summary).doesNotContain("com.example.phoneapp")
        assertThat(summary).doesNotContain("com.example.otherapp")
        assertThat(summary).contains(AuditReportFormatter.OTHER_APP)
    }

    @Test
    fun privateReportKeepsRealPackageNames() {
        val report = AuditReportFormatter.privateReport(result, ZoneOffset.UTC)

        assertThat(report).contains("com.example.phoneapp (300)")
        assertThat(report).contains("com.example.otherapp (21)")
    }

    @Test
    fun privateReportKeepsExactCountsAndLocalTimes() {
        val report = AuditReportFormatter.privateReport(result, ZoneOffset.ofHours(-5))

        assertThat(report).contains("| Steps | read | 4321 | Tue 15 Jan 2030, 06:59 |")
        assertThat(report).contains("Device types: watch (4000), phone (321)")
        assertThat(report).doesNotContain("—")
    }
}
