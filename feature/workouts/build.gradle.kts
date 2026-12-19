plugins {
    alias(libs.plugins.vitals.android.feature)
    alias(libs.plugins.vitals.android.screenshots)
}

dependencies {
    implementation(projects.core.charts)
    implementation(projects.core.datastore)
    implementation(projects.domain.insights)
}
