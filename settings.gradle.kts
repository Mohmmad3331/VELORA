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
rootProject.name = "VELORA"

include(
    ":app",
    ":core:common", ":core:designsystem", ":core:database", ":core:datastore",
    ":core:media", ":core:data", ":core:playback", ":core:ui", ":core:lyricsai",
    ":feature:home", ":feature:library", ":feature:search",
    ":feature:playlists", ":feature:nowplaying", ":feature:settings",
    ":feature:onboarding", ":feature:lyrics", ":feature:audiostudio", ":feature:musicdna",
    ":api:lyrics", ":api:onlinemusic",
)
