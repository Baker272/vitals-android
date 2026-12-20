package dev.baker272.vitals.data.samsunghealth

import android.content.Context

/** Built when the Samsung Health Data SDK is absent, as on public CI. */
internal object SamsungSdk {
    @Suppress("UnusedParameter") // Same signature as the SDK build.
    fun create(context: Context): SamsungHealthSource = NoOpSamsungHealthSource(SamsungHealthAvailability.NOT_BUILT)
}
