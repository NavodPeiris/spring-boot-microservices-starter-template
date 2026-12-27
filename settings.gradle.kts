pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    // Downloads the required JDK when it is not installed locally.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    // Repositories are declared here only; a module that adds its own fails the build.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "petcare"

include(
    ":libs:service-security",
    ":libs:test-support",
    ":services:admin-service",
    ":services:ai-service",
    ":services:auth-service",
    ":services:vets-service",
    ":services:visits-service",
)
