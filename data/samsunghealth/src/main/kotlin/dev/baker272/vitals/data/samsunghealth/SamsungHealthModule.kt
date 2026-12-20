package dev.baker272.vitals.data.samsunghealth

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Whether Tier 2 is part of this build: the SDK is built in and the gated capability is switched on. */
object SamsungTier {
    /** On when the switch is on and the private SDK is built in. Always false on public CI, which has no SDK. */
    val enabled: Boolean = BuildConfig.SAMSUNG_HEALTH_ENABLED && BuildConfig.SAMSUNG_SDK_PRESENT

    /** Whether the one-time year of body composition is read. Needs Tier 2 and its own switch, off by default. */
    val bodyHistoryEnabled: Boolean = enabled && BuildConfig.SAMSUNG_BODY_HISTORY_ENABLED
}

/** Provides the Tier 2 source, which stays a no-op unless the SDK is built in and the capability is switched on. */
@Module
@InstallIn(SingletonComponent::class)
object SamsungHealthModule {
    /** The Tier 2 source for this build. */
    @Provides
    @Singleton
    fun samsungHealthSource(@ApplicationContext context: Context): SamsungHealthSource =
        select(enabled = BuildConfig.SAMSUNG_HEALTH_ENABLED, sdkPresent = BuildConfig.SAMSUNG_SDK_PRESENT) { SamsungSdk.create(context) }

    /** The gate: the switch is checked first, so a disabled build never creates anything that touches the SDK. */
    internal fun select(enabled: Boolean, sdkPresent: Boolean, create: () -> SamsungHealthSource): SamsungHealthSource = when {
        !enabled -> NoOpSamsungHealthSource(SamsungHealthAvailability.DISABLED)
        !sdkPresent -> NoOpSamsungHealthSource(SamsungHealthAvailability.NOT_BUILT)
        else -> create()
    }
}
