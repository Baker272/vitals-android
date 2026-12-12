plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.hilt)
    alias(libs.plugins.vitals.android.room)
}

dependencies {
    api(projects.core.model)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.turbine)
}
