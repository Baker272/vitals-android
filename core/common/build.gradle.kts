plugins {
    alias(libs.plugins.vitals.jvm.library)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(projects.core.model)
}
