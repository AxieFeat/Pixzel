plugins {
    id("pixzel.base")
    id("pixzel.verification")
}

val layoutGroup = findProperty("group") ?: error("Project group not specified")
val layoutVersion = findProperty("version")?.toString() ?: error("Project version not specified")
val requestedVersion = providers.gradleProperty("publishingVersion")
    .orElse(providers.environmentVariable("PUBLISHING_VERSION"))
val remotePublication = providers.gradleProperty("publishRemote").orElse("false").get()
require(remotePublication in setOf("false", "true")) { "Use publishRemote=true or false." }
if (remotePublication == "true") {
    require(requestedVersion.isPresent) { "Remote publication requires an explicit publishingVersion." }
}

val uniformVersion = requestedVersion.orElse(layoutVersion).get()
require(uniformVersion.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,100}"))) { "Invalid publishing version." }
if (remotePublication == "true") {
    require(uniformVersion != layoutVersion) { "The local layout version must not be published remotely." }
}

allprojects {
    apply(plugin = "pixzel.base")

    group = layoutGroup
    version = uniformVersion
    description = rootProject.findProperty("description") as? String ?: ""
}
