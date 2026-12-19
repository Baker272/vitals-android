package dev.baker272.vitals.core.datastore

import kotlinx.coroutines.flow.Flow

/** Remembers whether the first-run welcome has been completed. Stored on the phone only. */
interface OnboardingStore {
    /** Emits true once the owner has finished the welcome screen. False on a fresh install. */
    val onboardingDone: Flow<Boolean>

    /** Records that the welcome screen is finished, whatever permissions were granted. */
    suspend fun markOnboardingDone()
}
