import java.util.Properties

plugins {
    alias(libs.plugins.vitals.android.application)
    alias(libs.plugins.vitals.android.compose)
    alias(libs.plugins.vitals.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing is read from a keystore.properties file or environment variables that never enter the repo.
val signingProps =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use(::load)
    }

fun signingValue(key: String): String? = signingProps.getProperty(key) ?: System.getenv("VITALS_${key.uppercase()}")

android {
    namespace = "dev.baker272.vitals"

    testOptions.unitTests.isIncludeAndroidResources = true

    defaultConfig {
        applicationId = "dev.baker272.vitals"
        versionCode = 4
        versionName = "0.1.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storePath = signingValue("store_file")
            if (storePath != null) {
                storeFile = file(storePath)
                storePassword = signingValue("store_password")
                keyAlias = signingValue("key_alias")
                keyPassword = signingValue("key_password")
            }
        }
    }

    buildTypes {
        debug {
            // Installs next to the release app and can never update over it.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else null
        }
        // Release-like build for :benchmark. Debug-signed so it runs on any device, never handed to the owner.
        create("benchmark") {
            initWith(getByName("release"))
            // Separate id so installing it never replaces the release-signed app or wipes its data.
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            isDebuggable = false
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    implementation(projects.data.repository)
    // Health Connect SDK status, permission set and permission screen for the onboarding gateway, plus the debug audit screen.
    implementation(projects.data.healthconnect)
    implementation(libs.androidx.health.connect.client)
    implementation(projects.core.datastore)
    // Tier 2, gated (D15). A no-op unless the private Samsung Health Data SDK AAR is present and the capability is on.
    implementation(projects.data.samsunghealth)
    rootProject
        .file("data/samsunghealth/libs")
        .listFiles { f -> f.name.startsWith("samsung-health-data-api-") && f.extension == "aar" }
        ?.singleOrNull()
        ?.let { aar ->
            implementation(files(aar))
            // The SDK's runtime dependencies; the local AAR carries no POM.
            implementation(libs.gson)
            implementation(libs.kotlin.parcelize.runtime)
        }

    implementation(projects.feature.onboarding)
    implementation(projects.feature.today)
    implementation(projects.feature.metric)
    implementation(projects.feature.workouts)
    implementation(projects.feature.sleep)
    implementation(projects.feature.insights)
    implementation(projects.feature.settings)

    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    // Synthetic fakes for the benchmark build type only. Never on the debug or release classpath.
    "benchmarkImplementation"(projects.core.testing)

    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
