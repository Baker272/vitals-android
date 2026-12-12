import com.android.build.api.dsl.LibraryExtension
import dev.baker272.vitals.buildlogic.configureKotlinAndroid
import dev.baker272.vitals.buildlogic.library
import dev.baker272.vitals.buildlogic.libs
import dev.baker272.vitals.buildlogic.vitalsNamespace
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Configures an Android library module with shared SDK levels, namespace and test dependencies. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                namespace = vitalsNamespace()
                testOptions.unitTests.isIncludeAndroidResources = true
                testOptions.unitTests.isReturnDefaultValues = true
            }
            dependencies {
                add("testImplementation", libs.library("junit4"))
                add("testImplementation", libs.library("truth"))
                add("testImplementation", libs.library("kotlinx-coroutines-test"))
                add("testImplementation", libs.library("turbine"))
            }
        }
    }
}
