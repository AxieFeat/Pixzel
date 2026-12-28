import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository

/**
 * Publish one uniform Pixzel version from the root project. Maven local is always credential-free; remote publication
 * must be explicitly enabled and uses the same GitHub Packages and Reposilite channels as Arc.
 */
if (!isPublishingSkipped()) {
    pluginManager.apply("maven-publish")

    val remote = providers.gradleProperty("publishRemote").orElse("false").get() == "true"

    if (!pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
        }
    }

    extensions.configure<PublishingExtension> {
        if (!pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
            publications {
                create<MavenPublication>("maven") {
                    groupId = rootProject.group.toString()
                    artifactId = project.name
                    version = project.version.toString()

                    from(project.components.getByName("java"))
                }
            }
        }

        if (remote) {
            require(providers.gradleProperty("arcRepositoryMode").orNull == "remote") {
                "Remote Pixzel publications must use an explicitly published Arc dependency."
            }
            val githubRepository = providers.gradleProperty("githubRepository")
                .orElse(providers.environmentVariable("GITHUB_REPOSITORY"))
                .orElse("AxieFeat/${rootProject.name}")
            val githubActor = providers.gradleProperty("gpr.user")
                .orElse(providers.environmentVariable("GITHUB_ACTOR"))
                .orElse(providers.environmentVariable("GITHUB_REPOSITORY_OWNER"))
            val githubToken = providers.gradleProperty("gpr.key")
                .orElse(providers.environmentVariable("GITHUB_TOKEN"))
            val reposiliteChannel = providers.gradleProperty("reposilite.channel")
                .orElse(providers.environmentVariable("PUBLISHING_CHANNEL"))
                .orNull ?: error("Specify an explicit Reposilite publishing channel.")
            require(reposiliteChannel == "snapshots" || reposiliteChannel == "releases") {
                "Invalid Reposilite channel '$reposiliteChannel': expected snapshots or releases."
            }

            val reposiliteUrl = providers.gradleProperty("reposilite.url")
                .orElse(providers.environmentVariable("REPOSILITE_URL"))
                .orElse("https://repo.arial.su/$reposiliteChannel")
            val reposiliteUsername = providers.gradleProperty("reposilite.user")
                .orElse(providers.environmentVariable("REPOSILITE_USERNAME"))
            val reposiliteToken = providers.gradleProperty("reposilite.token")
                .orElse(providers.environmentVariable("REPOSILITE_TOKEN"))

            repositories {
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/${githubRepository.get()}")

                    credentials {
                        username = githubActor.orNull
                        password = githubToken.orNull
                    }
                }

                maven {
                    name = "Reposilite"
                    url = uri(reposiliteUrl.get())

                    credentials {
                        username = reposiliteUsername.orNull
                        password = reposiliteToken.orNull
                    }
                }
            }

            tasks.withType<PublishToMavenRepository>().configureEach {
                doFirst {
                    val configured = when (repository.name) {
                        "GitHubPackages" -> !githubActor.orNull.isNullOrBlank() && !githubToken.orNull.isNullOrBlank()
                        "Reposilite" -> !reposiliteUsername.orNull.isNullOrBlank() && !reposiliteToken.orNull.isNullOrBlank()
                        else -> false
                    }
                    require(configured) { "Missing credentials for ${repository.name}." }
                }
            }
        }
    }

    if (!remote) {
        tasks.named("publish") {
            doFirst {
                error("Remote publication is disabled; use publishToMavenLocal for local development.")
            }
        }
    }
}

private fun Project.isPublishingSkipped(): Boolean =
    findProperty("skipPublishing")?.toString()?.equals("true", ignoreCase = true) == true
