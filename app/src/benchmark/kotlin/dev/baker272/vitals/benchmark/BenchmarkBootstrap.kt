package dev.baker272.vitals.benchmark

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.baker272.vitals.core.datastore.OnboardingStore
import kotlinx.coroutines.runBlocking

/** Hilt access to the onboarding store from outside the dependency graph. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface BootstrapEntryPoint {
    fun onboardingStore(): OnboardingStore
}

/**
 * Marks onboarding done before the first screen is created, so the benchmark build opens on Today with no taps.
 *
 * A content provider starts before `Application.onCreate`, which is the earliest hook that needs no extra dependency. It only
 * registers a callback; the store is touched in `onActivityPreCreated`, once Hilt is ready. The `benchmark` source set only.
 */
class BenchmarkBootstrap : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return false
        app.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                private var done = false

                override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
                    if (done) return
                    done = true
                    val store = EntryPointAccessors.fromApplication(app, BootstrapEntryPoint::class.java).onboardingStore()
                    runBlocking { store.markOnboardingDone() }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                override fun onActivityStarted(activity: Activity) = Unit

                override fun onActivityResumed(activity: Activity) = Unit

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            }
        )
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0
}
