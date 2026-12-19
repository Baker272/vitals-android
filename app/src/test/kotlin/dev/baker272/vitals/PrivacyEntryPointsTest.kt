package dev.baker272.vitals

import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.data.healthconnect.ACTION_SHOW_PERMISSIONS_RATIONALE
import dev.baker272.vitals.data.healthconnect.V01_READ_PERMISSIONS
import dev.baker272.vitals.data.healthconnect.isPermissionRationaleIntent
import dev.baker272.vitals.feature.settings.privacy.V01_PRIVACY_DATA_TYPES
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Health Connect must be able to reach the privacy screen, and the screen must cover every read (release gate G1). */
@RunWith(RobolectricTestRunner::class)
class PrivacyEntryPointsTest {
    private val packageManager: PackageManager = ApplicationProvider.getApplicationContext<android.app.Application>().packageManager

    @Test
    fun rationaleActionRoutesToPrivacy() {
        assertThat(isPermissionRationaleIntent(Intent(ACTION_SHOW_PERMISSIONS_RATIONALE))).isTrue()
    }

    @Test
    fun viewPermissionUsageActionRoutesToPrivacy() {
        assertThat(isPermissionRationaleIntent(Intent(Intent.ACTION_VIEW_PERMISSION_USAGE))).isTrue()
    }

    @Test
    fun otherIntentsDoNotRouteToPrivacy() {
        assertThat(isPermissionRationaleIntent(Intent(Intent.ACTION_MAIN))).isFalse()
        assertThat(isPermissionRationaleIntent(null)).isFalse()
    }

    @Test
    fun manifestResolvesRationaleActionToMainActivity() {
        val resolved = packageManager.queryIntentActivities(Intent(ACTION_SHOW_PERMISSIONS_RATIONALE), 0)
        assertThat(resolved.map { it.activityInfo.name }).contains("dev.baker272.vitals.MainActivity")
    }

    @Test
    fun manifestResolvesViewPermissionUsageToTheAlias() {
        val intent = Intent(Intent.ACTION_VIEW_PERMISSION_USAGE).addCategory("android.intent.category.HEALTH_PERMISSIONS")
        val resolved = packageManager.queryIntentActivities(intent, 0)
        assertThat(resolved.map { it.activityInfo.name }).contains("dev.baker272.vitals.ViewPermissionUsageActivity")
    }

    @Test
    fun privacyScreenListsEveryPermissionRead() {
        assertThat(V01_PRIVACY_DATA_TYPES).hasSize(V01_READ_PERMISSIONS.size)
    }
}
