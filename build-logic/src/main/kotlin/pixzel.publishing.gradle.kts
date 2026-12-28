import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

/**
 * Publish one uniform Pixzel version from the root project. Maven local is always credential-free; remote publication
 * registers only the explicitly selected named destinations and rejects aggregate publication.
 */
if (!isPublishingSkipped()) {
    pluginManager.apply("maven-publish")

    val remote = providers.gradleProperty("publishRemote").orElse("false").get() == "true"
    val githubTasks = setOf("publishAllPublicationsToGitHubPackagesRepository", "publishMavenPublicationToGitHubPackagesRepository")
    val reposiliteTasks = setOf("publishAllPublicationsToReposiliteRepository", "publishMavenPublicationToReposiliteRepository")
    val requested = gradle.startParameter.taskNames.map { it.substringAfterLast(':') }
    val github = remote && requested.any { it in githubTasks }
    val reposilite = remote && requested.any { it in reposiliteTasks }
    if (remote) {
        require((github || reposilite) && requested.all { it in githubTasks || it in reposiliteTasks }) {
            "Select explicit remote repository publication tasks; aggregate publish is not allowed."
        }
        require(providers.gradleProperty("arcRepositoryMode").orNull == "remote") {
            "Remote Pixzel publications must use an explicitly published Arc dependency."
        }
    }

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

        repositories {
            if (github) {
                val githubRepository = providers.gradleProperty("githubRepository")
                    .orElse(providers.environmentVariable("GITHUB_REPOSITORY"))
                    .orElse("AxieFeat/${rootProject.name}").get()
                require(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+").matches(githubRepository) &&
                        githubRepository.split('/').none { it == "." || it == ".." }) { "Invalid GitHub repository." }

                val githubActor = providers.gradleProperty("gpr.user")
                    .orElse(providers.environmentVariable("GITHUB_ACTOR"))
                    .orElse(providers.environmentVariable("GITHUB_REPOSITORY_OWNER"))
                val githubToken = providers.gradleProperty("gpr.key")
                    .orElse(providers.environmentVariable("GITHUB_TOKEN"))

                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/$githubRepository")

                    credentials {
                        username = requireNotNull(githubActor.orNull?.takeIf { it.isNotBlank() }) {
                            "GitHub Packages requires an actor."
                        }
                        password = requireNotNull(githubToken.orNull?.takeIf { it.isNotBlank() }) {
                            "GitHub Packages requires a token."
                        }
                    }
                }
            }

            if (reposilite) {
                val channel = providers.gradleProperty("reposilite.channel")
                    .orElse(providers.environmentVariable("PUBLISHING_CHANNEL"))
                    .orNull ?: error("Specify an explicit Reposilite publishing channel.")
                require(channel == "snapshots" || channel == "releases") {
                    "Invalid Reposilite channel '$channel': expected snapshots or releases."
                }
                require(channel != "releases" || !project.version.toString().endsWith("-SNAPSHOT")) {
                    "A Maven SNAPSHOT cannot be published to Reposilite releases."
                }

                val reposiliteUsername = providers.gradleProperty("reposilite.user")
                    .orElse(providers.environmentVariable("REPOSILITE_USERNAME"))
                val reposiliteToken = providers.gradleProperty("reposilite.token")
                    .orElse(providers.environmentVariable("REPOSILITE_TOKEN"))

                maven {
                    name = "Reposilite"
                    url = uri("https://repo.arial.su/$channel")

                    credentials {
                        username = requireNotNull(reposiliteUsername.orNull?.takeIf { it.isNotBlank() }) {
                            "Reposilite requires a username."
                        }
                        password = requireNotNull(reposiliteToken.orNull?.takeIf { it.isNotBlank() }) {
                            "Reposilite requires a token."
                        }
                    }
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
