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
rootProject.name = "byremote-tv"
include(":core-protocol")
include(":driver-atv")
include(":driver-vendor")
include(":driver-ir")
include(":driver-bthid")
include(":controller")
include(":data")
include(":app")
include(":hidprobe")
