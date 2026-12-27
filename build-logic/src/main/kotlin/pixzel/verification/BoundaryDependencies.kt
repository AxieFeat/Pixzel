package pixzel.verification

import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.FileCollectionDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.tasks.SourceSetContainer

/**
 * Verifies actual declared and resolved dependencies; repository catalogs alone are not dependencies.
 */
internal object BoundaryDependencies {

    fun verifyDeclarations(project: Project) {
        val sets = project.extensions.getByType(SourceSetContainer::class.java)
        for (set in sets) {
            val role = BoundaryRole.forSourceSet(project.name, set.name == "test")
            val compile = project.configurations.getByName(set.compileClasspathConfigurationName)
            val runtime = project.configurations.getByName(set.runtimeClasspathConfigurationName)

            // Include declarations inherited through custom configurations, but not build-tool classpaths.
            for (configuration in compile.hierarchy + runtime.hierarchy) {
                verifyConfiguration(project, configuration, role)
            }
        }
    }

    private fun verifyConfiguration(project: Project, configuration: Configuration, role: BoundaryRole) {
        for (dependency in configuration.dependencies.withType(ExternalModuleDependency::class.java)) {
            check(!role.rejectsDependency(dependency.group, dependency.name)) {
                "Forbidden declaration in ${project.path}:${configuration.name}: ${dependency.group}:${dependency.name}"
            }
        }

        for (dependency in configuration.dependencies.withType(FileCollectionDependency::class.java)) {
            for (file in dependency.files.files) {
                ConsumerClasses.verifyExplicitFile(file, role)
            }
        }
    }

    fun verifyCompileGraph(configuration: Configuration, role: BoundaryRole): Set<String> {
        val ids = configuration.incoming.resolutionResult.allComponents.map { it.id }

        for (id in ids.filterIsInstance<ModuleComponentIdentifier>()) {
            check(!role.rejectsDependency(id.group, id.module)) {
                "Forbidden compile component in ${configuration.name}: ${id.displayName}"
            }
        }

        val backendClasses = mutableSetOf<String>()
        for (artifact in configuration.incoming.artifacts.artifacts) {
            val id = artifact.id.componentIdentifier
            val classes = ConsumerClasses.archiveClasses(artifact.file)

            // Local file dependencies and shaded artifacts must not introduce native classes either.
            val nativeClass = classes.firstOrNull(BoundaryRole::isNativeLibraryType)
            check(nativeClass == null) { "Native classes on the compile classpath: $nativeClass in ${artifact.file.name}" }

            if (id is ModuleComponentIdentifier && id.group == "arc.engine" && BoundaryRole.isBackendArtifact(id.module)) {
                backendClasses.addAll(classes)
            }
        }

        verifyFileReferences(configuration, role, backendClasses)

        return backendClasses
    }

    fun verifyFileReferences(configuration: Configuration, role: BoundaryRole, backendClasses: Set<String>) {
        val files = configuration.allDependencies.withType(FileCollectionDependency::class.java)
                .flatMap { it.files.files }
                .toSet()

        for (file in files) {
            ConsumerClasses.verifyExplicitFile(file, role, backendClasses)
        }
    }
}
