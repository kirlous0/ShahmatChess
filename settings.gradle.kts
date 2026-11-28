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

rootProject.name = "ShahmatChess"

include(
    ":app",
    ":chess-core",
    ":chess-engine",
    ":chess-coach",
    ":local-ai",
    ":move-classification",
    ":puzzle-system",
    ":opening-explorer",
    ":analysis-system",
    ":training-system",
    ":database",
    ":themes",
    ":sound-system",
    ":ui-components"
)
