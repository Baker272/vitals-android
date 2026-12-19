package dev.baker272.vitals.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.baker272.vitals.data.healthconnect.V01_READ_PERMISSIONS
import dev.baker272.vitals.feature.onboarding.HealthConnectGateway
import dev.baker272.vitals.feature.onboarding.HealthConnectStatus
import javax.inject.Inject

/** Health Connect SDK implementation of the onboarding gateway. Lives in `:app`, which may depend on the data source. */
class AppHealthConnectGateway @Inject constructor(@ApplicationContext private val context: Context) : HealthConnectGateway {
    override fun status(): HealthConnectStatus = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
        else -> HealthConnectStatus.UNAVAILABLE
    }

    override val readPermissions: Set<String> = V01_READ_PERMISSIONS

    override val permissionContract: ActivityResultContract<Set<String>, Set<String>> =
        PermissionController.createRequestPermissionResultContract()

    override fun updateIntents(): List<Intent> = listOf(MARKET_URI, STORE_URL).map { uri ->
        Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        /** Opens the Play Store app directly. */
        const val MARKET_URI = "market://details?id=$PROVIDER_PACKAGE"

        /** The Health Connect listing on Google Play, from the Health Connect getting started guide. Used if no app takes [MARKET_URI]. */
        const val STORE_URL = "https://play.google.com/store/apps/details?id=$PROVIDER_PACKAGE"
    }
}
