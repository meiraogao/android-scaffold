pluginManagement {
    includeBuild("build-logic")
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "AndroidScaffold"
include(":app", ":core:common", ":core:result", ":core:network", ":core:datastore", ":core:designsystem", ":core:ui", ":feature:home")
