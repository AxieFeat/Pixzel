package pixzel.verification

import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.FileTree
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * Wires live source sets to a root source gate and a separate compiled consumer gate.
 */
object BoundaryTasks {

    private const val VERIFICATION_GROUP = "verification"

    /**
     * Registers the root boundary lifecycle.
     *
     * @param project Root project containing the classified consumer modules.
     *
     * @return Aggregate verification task.
     */
    fun register(project: Project): TaskProvider<Task> {
        val sources = project.tasks.register("verifyBoundarySources") {
            group = VERIFICATION_GROUP
            description = "Checks source references without resolving the Arc runtime."

            doLast {
                for (module in project.subprojects) {
                    verifySources(module)
                }
            }
        }

        val compiled = project.tasks.register("verifyConsumerClasses") {
            group = VERIFICATION_GROUP
            description = "Checks declarations, resolved compile graphs and actual consumer JVM classes."

            doLast {
                for (module in project.subprojects) {
                    verifyCompiled(module)
                }
            }
        }

        // Configure after every module has applied its JVM conventions and created its source sets.
        project.gradle.projectsEvaluated {
            for (module in project.subprojects) {
                val sets = module.extensions.getByType(SourceSetContainer::class.java)
                compiled.configure {
                    dependsOn(sets.map { set -> module.tasks.named(set.classesTaskName) })
                }
            }
        }

        return project.tasks.register("verifyBoundaries") {
            group = VERIFICATION_GROUP
            description = "Checks the public Arc consumption boundary in every live module."
            dependsOn(sources, compiled, project.gradle.includedBuild("build-logic").task(":boundaryPolicyChecks"))
        }
    }

    private fun verifySources(module: Project) {
        BoundaryDependencies.verifyDeclarations(module)

        val sets = module.extensions.getByType(SourceSetContainer::class.java)
        for (set in sets) {
            val role = role(module, set)
            for (file in liveSources(module, set)) {
                val violations = SourceBoundary.violations(file.readText(), role)
                check(violations.isEmpty()) { "Forbidden source references in ${module.relativePath(file)}: $violations" }
            }
        }
    }

    private fun verifyCompiled(module: Project) {
        BoundaryDependencies.verifyDeclarations(module)

        val sets = module.extensions.getByType(SourceSetContainer::class.java)
        for (set in sets) {
            val role = role(module, set)
            val configuration = module.configurations.getByName(set.compileClasspathConfigurationName)
            val backendClasses = BoundaryDependencies.verifyCompileGraph(configuration, role)
            val runtime = module.configurations.getByName(set.runtimeClasspathConfigurationName)
            BoundaryDependencies.verifyFileReferences(runtime, role, backendClasses)
            RuntimeBoundary.verify(runtime, role)
            val count = ConsumerClasses.verify(set.output.classesDirs.files, role, backendClasses)

            val sources = liveSources(module, set)
            check(sources.isEmpty || count > 0) { "Source set ${module.path}:${set.name} produced no consumer classes" }

            module.logger.lifecycle("Verified ${module.path}:${set.name}: $count consumer classes.")
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    private fun liveSources(module: Project, set: SourceSet): FileTree {
        val kotlin = module.extensions.getByType(KotlinJvmProjectExtension::class.java)
        val compilation = kotlin.target.compilations.getByName(set.name)
        val kotlinFiles = compilation.allKotlinSourceSets.map { it.allKotlinSources }

        // Source-set roots and include/exclude filters decide membership, not a repository path prefix.
        return module.files(kotlinFiles, set.java).asFileTree.matching { include("**/*.kt", "**/*.java") }
    }

    private fun role(module: Project, set: SourceSet): BoundaryRole {
        check(set.name == SourceSet.MAIN_SOURCE_SET_NAME || set.name == SourceSet.TEST_SOURCE_SET_NAME) {
            "Unclassified source set: ${module.path}:${set.name}"
        }

        return BoundaryRole.forSourceSet(module.name, set.name == SourceSet.TEST_SOURCE_SET_NAME)
    }
}
