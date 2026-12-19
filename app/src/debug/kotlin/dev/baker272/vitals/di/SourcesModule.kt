package dev.baker272.vitals.di

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.data.healthconnect.HealthConnectSource
import dev.baker272.vitals.data.healthconnect.mapper.RecordMapper
import dev.baker272.vitals.feature.onboarding.HealthConnectGateway
import dev.baker272.vitals.onboarding.AppHealthConnectGateway
import java.time.ZoneId
import javax.inject.Singleton

/**
 * Where data comes from in debug and release builds: Health Connect. The `benchmark` build type binds synthetic fakes in
 * its own source set instead, because Hilt cannot override a binding. Keep this file identical in `src/debug` and `src/release`.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SourcesModule {
    @Binds
    abstract fun gateway(impl: AppHealthConnectGateway): HealthConnectGateway

    /** Provides Health Connect as the Tier 1 [HealthSource]. */
    companion object {
        /** The Health Connect source. The client is created lazily, only once the SDK reports it is available. */
        @Provides
        @Singleton
        fun healthSource(@ApplicationContext context: Context): HealthSource {
            val client by lazy { HealthConnectClient.getOrCreate(context) }
            return HealthConnectSource(
                sdkStatus = { HealthConnectClient.getSdkStatus(context) },
                client = { client },
                mapper = RecordMapper(fallbackZone = ZoneId.systemDefault())
            )
        }
    }
}
