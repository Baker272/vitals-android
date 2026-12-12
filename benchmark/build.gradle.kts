plugins {
    alias(libs.plugins.vitals.android.test)
}

android {
    namespace = "dev.baker272.vitals.benchmark"
    targetProjectPath = ":app"
    // Benchmarks only make sense on a real device; the emulator gives misleading numbers.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
}

androidComponents {
    // Only the benchmark variant is useful; skip the others to keep CI fast.
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
