package dev.baker272.vitals.data.healthconnect

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class HealthConnectPermissionsTest {
    private val healthPermission = Regex("""android:name="(android\.permission\.health\.[A-Z_]+)"""")

    @Test
    fun v01SetIsExactlyTheTodayScreenReads() {
        assertThat(V01_READ_PERMISSIONS.map { it.removePrefix("android.permission.health.") })
            .containsExactly(
                "READ_STEPS",
                "READ_DISTANCE",
                "READ_HEART_RATE",
                "READ_RESTING_HEART_RATE",
                "READ_SLEEP",
                "READ_WEIGHT",
                "READ_EXERCISE"
            )
    }

    @Test
    fun mainManifestDeclaresExactlyTheV01Set() {
        // Unit tests run from the module directory.
        val manifest = File("../../app/src/main/AndroidManifest.xml").readText()
        val declared = healthPermission.findAll(manifest).map { it.groupValues[1] }.toSet()
        assertThat(declared).containsExactlyElementsIn(V01_READ_PERMISSIONS)
    }

    @Test
    fun v01NeverIncludesGatedPermissions() {
        val gated = listOf("HISTORY", "BACKGROUND", "ROUTE", "WRITE_")
        V01_READ_PERMISSIONS.forEach { permission -> gated.forEach { assertThat(permission).doesNotContain(it) } }
    }
}
