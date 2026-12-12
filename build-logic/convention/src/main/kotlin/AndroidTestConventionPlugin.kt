import com.android.build.api.dsl.TestExtension
import dev.baker272.vitals.buildlogic.configureKotlinAndroid
import dev.baker272.vitals.buildlogic.intVersion
import dev.baker272.vitals.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Configures an Android test module that targets `:app`, such as `:benchmark`. */
class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.test")
            extensions.configure<TestExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = libs.intVersion("targetSdk")
            }
        }
    }
}
