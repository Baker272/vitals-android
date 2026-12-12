plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.hilt)
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.datastore.preferences)
}
