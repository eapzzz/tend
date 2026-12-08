pluginManagement {
    repositories {
        google()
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
rootProject.name = "tend"
include(":core", ":server")
// The server Docker build has no Android SDK.
if (System.getenv("TEND_SKIP_ANDROID") == null) include(":android")
