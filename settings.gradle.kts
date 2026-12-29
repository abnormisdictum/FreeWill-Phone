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
rootProject.name = "GjallarhornPhone"

include(":contracts", ":app")
// Every folder in modules/ is one feature. A module may use :contracts and nothing else of ours.
rootDir.resolve("modules").listFiles { file -> file.isDirectory }!!.sorted().forEach { include(":modules:${it.name}") }
