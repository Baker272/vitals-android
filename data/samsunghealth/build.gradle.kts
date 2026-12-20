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
 */
val samsungSdkAar: File? =
    file("libs")
        .listFiles { f ->
            f.name.startsWith("samsung-health-data-api-") && f.extension == "aar"
        }?.singleOrNull()
val samsungHealthEnabled: Boolean = providers.gradleProperty("vitals.samsungHealth.enabled").orNull.toBoolean()

android {
    buildFeatures {
        buildConfig = true
    }
    defaultConfig {
        buildConfigField("boolean", "SAMSUNG_SDK_PRESENT", (samsungSdkAar != null).toString())
        buildConfigField("boolean", "SAMSUNG_HEALTH_ENABLED", samsungHealthEnabled.toString())
    }
    sourceSets
        .getByName("main")
        .kotlin.directories
        .add(if (samsungSdkAar != null) "src/sdk/kotlin" else "src/noop/kotlin")
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.coroutines.core)
    if (samsungSdkAar != null) {
        // The app packages the AAR; a library may only compile against a local AAR.
        compileOnly(files(samsungSdkAar))
    }
}
