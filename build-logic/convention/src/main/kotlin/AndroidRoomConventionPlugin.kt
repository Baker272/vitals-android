import androidx.room.gradle.RoomExtension
import com.android.build.api.dsl.LibraryExtension
import dev.baker272.vitals.buildlogic.library
import dev.baker272.vitals.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Adds Room with KSP and exports the schema to `schemas/` so every migration is reviewable. */
class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("androidx.room")
            extensions.configure<RoomExtension> {
                schemaDirectory("$projectDir/schemas")
            }
            // The Room plugin only adds exported schemas to androidTest assets. Robolectric migration tests need them too.
            extensions.configure<LibraryExtension> {
                sourceSets.getByName("test").assets.directories.add("$projectDir/schemas")
            }
            dependencies {
                add("implementation", libs.library("androidx-room-runtime"))
                add("implementation", libs.library("androidx-room-ktx"))
                add("ksp", libs.library("androidx-room-compiler"))
                add("testImplementation", libs.library("androidx-room-testing"))
            }
        }
    }
}
