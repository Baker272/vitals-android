plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.hilt)
}

/*
 * Samsung Health Data SDK (Tier 2, gated, decision D15).
 *
 * The SDK is a proprietary AAR kept in the private project files, never in this public repository. When
 * libs/samsung-health-data-api-*.aar is present, the real source in src/sdk compiles against it. When it is absent,
 * as on public CI, src/noop compiles instead and the module is a no-op. Either way nothing reaches the SDK until
 * vitals.samsungHealth.enabled is true, which needs a W8 review and the owner's approval.
 *
 * Until the sync review and the owner's decision card, the property switches Tier 2 on in the debug build type only
 * (W8 condition A1). Release builds always get SAMSUNG_HEALTH_ENABLED=false, whatever the property says. The debug
 * build also gets the debug-only Tier 2 audit, from src/sdkDebug or src/noopDebug to match the AAR.
 */
val samsungSdkAar: File? =
    file("libs")
        .listFiles { f ->
            f.name.startsWith("samsung-health-data-api-") && f.extension == "aar"
        }?.singleOrNull()
val samsungHealthEnabled: Boolean = providers.gradleProperty("vitals.samsungHealth.enabled").orNull.toBoolean()

// One-time read of up to a year of body composition (weight and body fat). Its own gate, off by default even with Tier 2
// on, and decided on its own decision card (W8 review of the Tier 2 mapper proposal).
val samsungBodyHistoryEnabled: Boolean = providers.gradleProperty("vitals.samsungHealth.bodyHistory.enabled").orNull.toBoolean()

android {
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("boolean", "SAMSUNG_SDK_PRESENT", (samsungSdkAar != null).toString())
    }
    buildTypes {
        getByName("debug") {
            buildConfigField("boolean", "SAMSUNG_HEALTH_ENABLED", samsungHealthEnabled.toString())
            buildConfigField("boolean", "SAMSUNG_BODY_HISTORY_ENABLED", samsungBodyHistoryEnabled.toString())
        }
        getByName("release") {
            buildConfigField("boolean", "SAMSUNG_HEALTH_ENABLED", "false")
            buildConfigField("boolean", "SAMSUNG_BODY_HISTORY_ENABLED", "false")
        }
    }
    sourceSets
        .getByName("main")
        .kotlin.directories
        .add(if (samsungSdkAar != null) "src/sdk/kotlin" else "src/noop/kotlin")
    sourceSets
        .getByName("debug")
        .kotlin.directories
        .add(if (samsungSdkAar != null) "src/sdkDebug/kotlin" else "src/noopDebug/kotlin")
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.coroutines.core)
    if (samsungSdkAar != null) {
        // The app packages the AAR; a library may only compile against a local AAR.
        compileOnly(files(samsungSdkAar))
    }
}
