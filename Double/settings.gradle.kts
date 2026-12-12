pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Double"
include(":app", ":core:domain", ":core:agent", ":core:memory")
project(":core:domain").projectDir = file("core/domain")
project(":core:agent").projectDir = file("core/agent")
project(":core:memory").projectDir = file("core/memory")
