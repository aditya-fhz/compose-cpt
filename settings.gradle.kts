pluginManagement {
    repositories {
        google()
        // Mirror Maven Central dari Google, ditaruh sebelum Maven Central dan
        // Gradle Plugin Portal supaya tidak kena HTTP 429 di CI.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}
rootProject.name = "ComposeCepat"
include(":app")
