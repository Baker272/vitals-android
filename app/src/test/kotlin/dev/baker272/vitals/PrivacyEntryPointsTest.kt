package dev.baker272.vitals

import android.content.Intent
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.data.healthconnect.ACTION_SHOW_PERMISSIONS_RATIONALE
import dev.baker272.vitals.data.healthconnect.V01_READ_PERMISSIONS
import dev.baker272.vitals.data.healthconnect.isPermissionRationaleIntent
import dev.baker272.vitals.feature.settings.privacy.V01_PRIVACY_DATA_TYPES
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.w3c.dom.Element

/** Health Connect must be able to reach the privacy screen, and the screen must cover every read (release gate G1). */
@RunWith(RobolectricTestRunner::class)
class PrivacyEntryPointsTest {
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
    fun manifestSendsRationaleActionToMainActivity() {
        val activity = manifestElements("activity").single { it.getAttribute("android:name") == ".MainActivity" }
        assertThat(actionsOf(activity)).contains(ACTION_SHOW_PERMISSIONS_RATIONALE)
    }

    @Test
    fun manifestAliasForViewPermissionUsageTargetsMainActivity() {
        val alias = manifestElements("activity-alias").single { it.getAttribute("android:name") == ".ViewPermissionUsageActivity" }
        assertThat(alias.getAttribute("android:targetActivity")).isEqualTo(".MainActivity")
        assertThat(alias.getAttribute("android:exported")).isEqualTo("true")
        assertThat(actionsOf(alias)).contains(Intent.ACTION_VIEW_PERMISSION_USAGE)
        val categories = alias.getElementsByTagName("category")
        assertThat((0 until categories.length).map { (categories.item(it) as Element).getAttribute("android:name") })
            .contains("android.intent.category.HEALTH_PERMISSIONS")
    }

    private fun manifestElements(tag: String): List<Element> {
        // Unit tests run from the module directory.
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val nodes = document.getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun actionsOf(element: Element): List<String> {
        val actions = element.getElementsByTagName("action")
        return (0 until actions.length).map { (actions.item(it) as Element).getAttribute("android:name") }
    }

    @Test
    fun privacyScreenListsEveryPermissionRead() {
        val permissionByKey =
            mapOf(
                "steps" to "READ_STEPS",
                "distance" to "READ_DISTANCE",
                "heart_rate" to "READ_HEART_RATE",
                "oxygen_saturation" to "READ_OXYGEN_SATURATION",
                "sleep" to "READ_SLEEP",
                "weight" to "READ_WEIGHT",
                "exercise" to "READ_EXERCISE"
            )
        val listed = V01_PRIVACY_DATA_TYPES.map { "android.permission.health." + permissionByKey.getValue(it.key) }
        assertThat(listed).containsExactlyElementsIn(V01_READ_PERMISSIONS)
    }
}
