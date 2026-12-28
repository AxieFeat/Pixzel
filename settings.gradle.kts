@file:Suppress("UnstableApiUsage")

pluginManagement {
    includeBuild("build-logic")

    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "pixzel"

val arcRepositoryMode = providers.gradleProperty("arcRepositoryMode").orElse("local").get()
val arcVersion = providers.gradleProperty("arcVersion").orNull
val arcChannel = providers.gradleProperty("arcRepositoryChannel").orNull
val publishRemote = providers.gradleProperty("publishRemote").orElse("false").get()

require(arcRepositoryMode == "local" || arcRepositoryMode == "remote") { "Use arcRepositoryMode=local or remote." }
require(publishRemote == "false" || publishRemote == "true") { "Use publishRemote=true or false." }
if (arcRepositoryMode == "local") {
    require(arcVersion == null && arcChannel == null) { "Local Arc uses the pinned catalog version and Maven local only." }
    require(publishRemote == "false") { "Remote publication requires an explicitly published Arc dependency." }
} else {
    require(arcVersion != null && arcVersion.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,100}")) &&
        arcVersion != "1.0-layout-SNAPSHOT") { "Supply the exact remotely published Arc version." }
    require(arcChannel == "snapshots" || arcChannel == "releases") { "Specify arcRepositoryChannel=snapshots or releases." }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS

    repositories {
        exclusiveContent {
            forRepository {
                if (arcRepositoryMode == "local") {
                    mavenLocal {
                        name = "ArcMavenLocal"
                        metadataSources {
                            gradleMetadata()
                            mavenPom()
                        }
                    }
                } else {
                    maven("https://repo.arial.su/$arcChannel/") {
                        name = "PublishedArc"
                        metadataSources {
                            gradleMetadata()
                            mavenPom()
                        }
                    }
                }
            }

            filter {
                includeGroup("arc.engine")
            }
        }

        mavenCentral()
        maven("https://repo.arial.su/snapshots/")
        maven("https://repo.arial.su/releases/")
    }
}

project("core")
project("common")
project("test")
project("samples")
project("arc")
project("demo")

/**
 * Includes a module with the root project prefix.
 */
fun project(moduleName: String) {
    include("${rootProject.name}-$moduleName")
}
