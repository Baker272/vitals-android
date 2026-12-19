plugins {
    alias(libs.plugins.vitals.android.feature)
    alias(libs.plugins.vitals.android.screenshots)
}

dependencies {
    implementation(projects.core.datastore)
    implementation(libs.androidx.activity.compose)
}
