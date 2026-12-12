import dev.baker272.vitals.buildlogic.library
import dev.baker272.vitals.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/**
 * Configures a `:feature:*` module. Features may depend on core, domain and `:data:repository`,
 * never on another feature and never on a data source module such as `:data:healthconnect`.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("vitals.android.library")
            pluginManager.apply("vitals.android.compose")
            pluginManager.apply("vitals.android.hilt")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            dependencies {
                add("implementation", project(":core:model"))
                add("implementation", project(":core:common"))
                add("implementation", project(":core:designsystem"))
                add("implementation", project(":data:repository"))
                add("implementation", libs.library("androidx-hilt-navigation-compose"))
                add("implementation", libs.library("androidx-lifecycle-runtime-compose"))
                add("implementation", libs.library("androidx-lifecycle-viewmodel-compose"))
                add("implementation", libs.library("androidx-navigation-compose"))
                add("implementation", libs.library("kotlinx-serialization-json"))
                add("testImplementation", project(":core:testing"))
            }
            configurations.configureEach {
                dependencies.whenObjectAdded {
                    val path = (this as? org.gradle.api.artifacts.ProjectDependency)?.path ?: return@whenObjectAdded
                    val forbidden =
                        path != target.path && (path.startsWith(":feature:") || (path.startsWith(":data:") && path != ":data:repository"))
                    check(!forbidden) {
                        "${target.path} must not depend on $path. Features depend on core, domain and :data:repository only."
                    }
                }
            }
        }
    }
}
