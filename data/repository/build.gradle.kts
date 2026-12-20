plugins {
    alias(libs.plugins.vitals.android.library)
    alias(libs.plugins.vitals.android.hilt)
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.common)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(projects.data.healthconnect)
    implementation(projects.data.samsunghealth)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(projects.core.testing)
    testImplementation(projects.domain.insights)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
}
