rootProject.name = "Scent"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// SERVER_ONLY=true (set by server/Dockerfile) builds the server without the Android SDK: the
// app module is left out, and :contracts and :shared skip their Android target.
if (providers.environmentVariable("SERVER_ONLY").orNull == null) {
    include(":composeApp")
}
include(":contracts")
include(":server")
include(":shared")