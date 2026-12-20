package dev.baker272.vitals.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides the settings DataStore and the stores built on it. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataStoreModule {
    @Binds
    abstract fun onboardingStore(impl: DataStoreOnboardingStore): OnboardingStore

    @Binds
    abstract fun appearanceStore(impl: DataStoreAppearanceStore): AppearanceStore

    @Binds
    abstract fun settingsStore(impl: DataStoreSettingsStore): SettingsStore

    internal companion object {
        @Provides
        @Singleton
        fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
    }
}
