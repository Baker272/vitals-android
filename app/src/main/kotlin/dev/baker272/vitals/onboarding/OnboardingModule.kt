package dev.baker272.vitals.onboarding

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.feature.onboarding.HealthConnectGateway

/** Binds the Health Connect gateway that the onboarding feature uses. */
@Module
@InstallIn(SingletonComponent::class)
abstract class OnboardingModule {
    @Binds
    abstract fun gateway(impl: AppHealthConnectGateway): HealthConnectGateway
}
