import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.provider.Provider

/**
 * Use the pinned Arc module and version from Maven local by default. Deliberate remote publication selects one
 * explicitly published dependency version in settings; declared dependency coordinates follow that selection.
 */
fun Project.arcDependency(alias: Provider<MinimalExternalModuleDependency>): String {
    val dependency = alias.get()
    val module = dependency.module
    require(module.group == "arc.engine") { "Only Arc catalog aliases are accepted." }
    val mode = providers.gradleProperty("arcRepositoryMode").orElse("local").get()
    val selected = when (mode) {
        "local" -> dependency.versionConstraint.requiredVersion
        "remote" -> providers.gradleProperty("arcVersion").get()
        else -> error("Unsupported Arc dependency repository mode: $mode")
    }
    require(selected.isNotBlank()) { "An exact Arc dependency version is required." }

    return "${module.group}:${module.name}:$selected"
}
