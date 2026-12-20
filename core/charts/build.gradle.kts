plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.compose)
    alias(libs.plugins.vitals.android.screenshots)
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.designsystem)
    implementation(libs.vico.compose.m3)

    testImplementation(projects.core.testing)
}
