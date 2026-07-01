pluginManagement {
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

// Type-safe project accessors (e.g. `projects.core.model`) instead of string paths.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "doodle-tool"

include(":app")

include(":core:common")
include(":core:model")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")

include(":feature:ai")
include(":feature:capture")
include(":feature:vision")
include(":feature:gesture")
include(":feature:accessibility")
include(":feature:overlay")
include(":feature:session")
