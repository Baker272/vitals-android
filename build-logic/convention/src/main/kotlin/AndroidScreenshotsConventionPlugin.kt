import dev.baker272.vitals.buildlogic.library
import dev.baker272.vitals.buildlogic.libs
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Opts an Android library module into Roborazzi screenshot tests that run on the JVM through Robolectric.
 *
 * Goldens live in `src/test/snapshots`. They are recorded in CI by the `screenshots-record` workflow, never
 * on a developer machine, and checked by `verifyRoborazziDebug`. Apply after `vitals.android.library` and
 * `vitals.android.compose`.
 */
class AndroidScreenshotsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("io.github.takahirom.roborazzi")
            extensions.configure<RoborazziExtension> {
                outputDir.set(layout.projectDirectory.dir("src/test/snapshots"))
            }
            dependencies {
                add("testImplementation", platform(libs.library("androidx-compose-bom")))
                add("testImplementation", libs.library("robolectric"))
                add("testImplementation", libs.library("roborazzi"))
                add("testImplementation", libs.library("roborazzi-compose"))
                add("testImplementation", libs.library("androidx-compose-ui-test-junit4"))
                add("debugImplementation", libs.library("androidx-compose-ui-test-manifest"))
            }
        }
    }
}
