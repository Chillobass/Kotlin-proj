plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("gradle/libs.spring.versions.toml"))
        }
    }
}

rootProject.name = "tenderhub"

include(
    "common",
    "users",
    "tenders",
    "bidding",
    "notifications",
    "contracts",
    "app",
)
