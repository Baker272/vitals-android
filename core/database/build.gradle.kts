plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.hilt)
    alias(libs.plugins.vitals.android.room)
}

dependencies {
    implementation(projects.core.model)
}
