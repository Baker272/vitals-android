package dev.baker272.vitals.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.data.healthconnect.mapper.RecordMapper
import java.time.ZoneId
import javax.inject.Singleton

/** Provides Health Connect as the Tier 1 [HealthSource]. */
@Module
@InstallIn(SingletonComponent::class)
object HealthConnectModule {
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
