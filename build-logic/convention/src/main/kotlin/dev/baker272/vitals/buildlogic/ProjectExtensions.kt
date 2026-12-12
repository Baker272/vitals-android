package dev.baker272.vitals.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

/** The shared `libs` version catalog. */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Looks up a library alias in the version catalog, failing the build if it is missing. */
internal fun VersionCatalog.library(alias: String): Provider<MinimalExternalModuleDependency> =
    findLibrary(alias).orElseThrow { IllegalStateException("Missing library alias '$alias' in libs.versions.toml") }

/** Looks up a version in the version catalog as an integer, failing the build if it is missing. */
internal fun VersionCatalog.intVersion(alias: String): Int =
    findVersion(alias).orElseThrow { IllegalStateException("Missing version '$alias' in libs.versions.toml") }
        .requiredVersion
        .toInt()

/** Derives a module namespace from its Gradle path, for example `:core:model` to `dev.baker272.vitals.core.model`. */
internal fun Project.vitalsNamespace(): String = "dev.baker272.vitals" + path.replace(':', '.').replace('-', '_')
