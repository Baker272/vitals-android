plugins {
    alias(libs.plugins.vitals.android.feature)
}

dependencies {
    implementation(projects.core.charts)
    implementation(projects.domain.insights)
}
