plugins {
    alias(libs.plugins.vitals.android.library)
}

dependencies {
    api(projects.core.model)
    api(projects.core.common)
    api(projects.core.datastore)
    api(projects.data.repository)
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.junit4)
    api(libs.kotlinx.coroutines.test)
    api(libs.truth)
    api(libs.turbine)
}
