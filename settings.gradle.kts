pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "vitals"

include(":app")
include(":benchmark")

include(":core:model")
include(":core:common")
include(":core:designsystem")
include(":core:charts")
include(":core:database")
include(":core:datastore")
include(":core:testing")

include(":data:healthconnect")
include(":data:repository")

include(":domain:insights")

include(":feature:onboarding")
include(":feature:today")
include(":feature:metric")
include(":feature:workouts")
include(":feature:sleep")
include(":feature:insights")
include(":feature:settings")

// Gated modules, added only when their workstream is opened:
include(":data:samsunghealth") // W9, Samsung Health Data SDK (Tier 2, gated)
// include(":widget")              // W6, Glance widget
// include(":wear")                // W10, Wear OS companion
