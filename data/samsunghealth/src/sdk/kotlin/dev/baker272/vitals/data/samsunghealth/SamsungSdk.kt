package dev.baker272.vitals.data.samsunghealth

import android.content.Context
import com.samsung.android.sdk.health.data.HealthDataService

/** Built only when the Samsung Health Data SDK AAR is in `libs/`. */
internal object SamsungSdk {
    fun create(context: Context): SamsungHealthSource = SdkSamsungHealthSource { HealthDataService.getStore(context) }
}
