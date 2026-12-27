import pixzel.verification.BoundaryTasks

/**
 * Checks public Arc consumption and the project's multiline KDoc convention.
 */
val verifyBoundaries = BoundaryTasks.register(project)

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
    dependsOn(verifyBoundaries, verifyCodeStyle)
}
