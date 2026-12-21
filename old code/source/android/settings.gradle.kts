pluginManagement {
    repositories {
        google()
        maven { url = uri("https://redirector.gvt1.com/edgedl/android/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://redirector.gvt1.com/edgedl/android/maven2/") }
        mavenCentral()
    }
}

rootProject.name = "SIFT"
include(":app")
