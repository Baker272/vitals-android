import com.android.build.api.dsl.ApplicationExtension
import dev.baker272.vitals.buildlogic.configureKotlinAndroid
import dev.baker272.vitals.buildlogic.intVersion
import dev.baker272.vitals.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Configures the `:app` module: SDK levels, Kotlin, and release defaults. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = libs.intVersion("targetSdk")
            }
        }
    }
}
