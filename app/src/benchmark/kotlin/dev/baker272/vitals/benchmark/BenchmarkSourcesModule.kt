package dev.baker272.vitals.benchmark

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDatasets
import dev.baker272.vitals.feature.onboarding.HealthConnectGateway
import dev.baker272.vitals.feature.onboarding.HealthConnectStatus
import java.time.LocalDate
import javax.inject.Singleton

/**
 * Data sources for the `benchmark` build type only: a year of synthetic data and a Health Connect gateway that is always
 * available. Nothing here exists in debug or release builds, and nothing reads real data.
 */
@Module
@InstallIn(SingletonComponent::class)
object BenchmarkSourcesModule {
    /** A year of synthetic data ending today, so Today and metric detail look current. */
    @Provides
    @Singleton
    fun healthSource(): HealthSource = FakeHealthSource(SyntheticDatasets.fullYear(end = LocalDate.now()))

    @Provides
    @Singleton
    fun gateway(): HealthConnectGateway = AlwaysAvailableGateway
}

/** Says Health Connect is available and never shows a permission screen. */
private object AlwaysAvailableGateway : HealthConnectGateway {
    override fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

    override val readPermissions: Set<String> = emptySet()

    override val permissionContract: ActivityResultContract<Set<String>, Set<String>> =
        object : ActivityResultContract<Set<String>, Set<String>>() {
            override fun createIntent(context: Context, input: Set<String>) = Intent()

            override fun parseResult(resultCode: Int, intent: Intent?): Set<String> = emptySet()
        }

    override fun updateIntents(): List<Intent> = emptyList()
}
