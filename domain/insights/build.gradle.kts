plugins {
    alias(libs.plugins.vitals.jvm.library)
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.common)
}
