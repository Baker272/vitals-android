package dev.baker272.vitals.feature.settings.privacy

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PrivacyDataTypeTest {
    @Test
    fun listsTheSevenV01Reads() {
        assertThat(V01_PRIVACY_DATA_TYPES.map { it.key })
            .containsExactly("steps", "distance", "heart_rate", "oxygen_saturation", "sleep", "weight", "exercise")
            .inOrder()
    }

    @Test
    fun everyEntryHasItsOwnStrings() {
        assertThat(V01_PRIVACY_DATA_TYPES.map { it.titleRes }.toSet()).hasSize(V01_PRIVACY_DATA_TYPES.size)
        assertThat(V01_PRIVACY_DATA_TYPES.map { it.whyRes }.toSet()).hasSize(V01_PRIVACY_DATA_TYPES.size)
    }
}
