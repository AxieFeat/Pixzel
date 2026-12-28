import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier

/**
 * Checks source boundaries and the project's multiline KDoc convention.
 */
val expectedModules = setOf("pixzel-core", "pixzel-common", "pixzel-test", "pixzel-samples", "pixzel-arc", "pixzel-demo")
val verifyLayout = tasks.register("verifyLayout") {
    group = "verification"
    description = "Checks the retained module names, coordinates and root packages."

    doLast {
        check(subprojects.map { it.name }.toSet() == expectedModules) { "A Pixzel IDE module is missing or renamed." }
        check(rootProject.group == "pixzel.engine") { "Unexpected root group." }
        for (module in subprojects) {
            check(module.group == rootProject.group && module.version == rootProject.version) {
                "Module coordinate differs from the root: ${module.path}"
            }
            fileTree(module.projectDir.resolve("src")).matching { include("**/*.kt", "**/*.java") }.forEach { source ->
                check(Regex("(?m)^package pixzel(?:\\.|$)").containsMatchIn(source.readText())) {
                    "Unexpected live package: $source"
                }
            }
        }
    }
}

val verifyBoundaries = tasks.register("verifyBoundaries") {
    group = "verification"
    description = "Checks independent layers and the neutral Arc adapter for forbidden imports or direct backend dependencies."

    doLast {
        listOf("pixzel-core", "pixzel-common").forEach { module ->
            fileTree("$module/src").matching { include("**/*.kt") }.forEach { source ->
                check(
                    !Regex("(?m)^import (arc\\.|org\\.lwjgl\\.|org\\.joml\\.|java\\.awt\\.|javax\\.swing\\.)")
                        .containsMatchIn(source.readText())
                ) {
                    "Forbidden independent-layer dependency: $source"
                }
            }
        }
        listOf("pixzel-test", "pixzel-samples").forEach { module ->
            fileTree("$module/src").matching { include("**/*.kt") }.forEach { source ->
                check(!Regex("(?m)^import (arc\\.|org\\.lwjgl\\.|org\\.joml\\.)").containsMatchIn(source.readText())) {
                    "Renderer dependency leaked into a portable fixture or sample: $source"
                }
            }
        }

        fileTree("pixzel-arc/src").matching { include("**/*.kt") }.forEach { source ->
            check(!Regex("(?m)^import (org\\.lwjgl\\.|arc\\.gl\\.|arc\\.vk\\.|arc\\.window\\.glfw\\.)")
                .containsMatchIn(source.readText())) {
                "Concrete technology leaked into adapter: $source"
            }
        }
        fileTree("pixzel-demo/src").matching { include("**/*.kt") }.forEach { source ->
            val disallowed = source.readLines().filter { line ->
                line.startsWith("import org.lwjgl.") ||
                    (line.startsWith("import arc.gl.") && line != "import arc.gl.OpenGL") ||
                    (line.startsWith("import arc.vk.") && line != "import arc.vk.Vulkan") ||
                    line.startsWith("import arc.window.glfw.")
            }
            check(disallowed.isEmpty()) { "Demo may select public Arc backends, not backend internals: $source" }
        }
        val directDependencies = file("gradle/libs.versions.toml").readText() +
            subprojects.joinToString("\n") { it.buildFile.readText() }
        check("org.lwjgl:" !in directDependencies && "libs.lwjgl" !in directDependencies) {
            "Direct LWJGL dependency bypasses Arc."
        }
    }
}

val arcCatalog = rootProject.extensions.getByType<VersionCatalogsExtension>().named("libs")

/**
 * Resolves the actual Arc consumer configurations only when explicitly requested. It is not part of headless CI.
 */
tasks.register("verifyArcResolution") {
    group = "verification"
    description = "Checks the exact selected Arc Maven coordinate and rejects composite/old Arc artifacts."

    doLast {
        val mode = providers.gradleProperty("arcRepositoryMode").orElse("local").get()
        val version = if (mode == "local") arcCatalog.findVersion("arc").get().requiredVersion
            else providers.gradleProperty("arcVersion").get()
        for (name in listOf("pixzel-arc", "pixzel-demo")) {
            val module = project(":$name")
            for (lane in listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")) {
                val configuration = module.configurations.getByName(lane)
                val components = configuration.incoming.resolutionResult.allComponents.map { it.id }
                val foreignArc = components.filterIsInstance<ProjectComponentIdentifier>().filter {
                    it.build.buildPath != ":" || it.projectPath.substringAfterLast(':').startsWith("arc-")
                }
                check(foreignArc.isEmpty()) { "Arc must be a Maven dependency, not an included project: $name/$lane" }
                val resolved = components.filterIsInstance<ModuleComponentIdentifier>().filter { it.group == "arc.engine" }
                check(resolved.all { it.version == version }) { "Unexpected Arc version: $name/$lane $resolved" }
                if (lane == "compileClasspath" || name == "pixzel-demo") {
                    check(resolved.isNotEmpty()) { "Missing Arc Maven graph: $name/$lane" }
                }
                resolved.sortedBy { it.module }.forEach { println("ARC_DEPENDENCY $mode $name/$lane ${it.group}:${it.module}:${it.version}") }
            }
        }
    }
}

val verifyCodeStyle = tasks.register("verifyCodeStyle") {
    group = "verification"
    description = "Checks that live Kotlin sources and build scripts use multiline KDoc."

    doLast {
        val singleLineKDoc = Regex("(?m)^[\\t ]*/\\*\\*[^\\r\\n]*\\*/")
        val sources = fileTree(rootDir) {
            include("*.gradle.kts", "build-logic/**/*.kt", "build-logic/**/*.kts", "pixzel-*/**/*.kt", "pixzel-*/*.gradle.kts")
            exclude("**/build/**", "**/.gradle/**", "**/.kotlin/**")
        }
        sources.forEach { source ->
            check(!singleLineKDoc.containsMatchIn(source.readText())) {
                "Single-line KDoc must be expanded: $source"
            }
        }
    }
}

tasks.named("check") {
    dependsOn(verifyLayout, verifyBoundaries, verifyCodeStyle)
}
