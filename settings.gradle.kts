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
        maven { url = uri("https://www.jfrog.io/artifactory/open-source-maven-release/") }
        maven { url = uri("https://www.jfrog.io/artifactory/open-source-maven-snapshot/") }
    }
}

rootProject.name = "voice room 33"
include(":app")
