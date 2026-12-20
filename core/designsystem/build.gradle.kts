plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.compose)
    alias(libs.plugins.vitals.android.screenshots)
}

dependencies {
    api(projects.core.common)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.material3.adaptive)
    api(libs.androidx.compose.material3.adaptive.layout)
    api(libs.androidx.compose.material3.adaptive.navigation)
    implementation(libs.androidx.window)
    implementation(libs.haze)
    implementation(libs.haze.blur)
}
