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

rootProject.name = "ProjectDownload"

include(":app")
include(":core:model")
include(":core:database")
include(":core:rules")
include(":core:network")
include(":core:service")
include(":engine:api")
include(":engine:http")
include(":engine:ytdlp")
include(":engine:torrent")
include(":feature:anime")
