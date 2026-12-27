package pixzel.verification

import java.nio.file.Files
import java.nio.file.Path

/**
 * Exercises the verifier with source controls and real JVM-generated class descriptors.
 */
object BoundaryPolicyChecks {

    @JvmStatic
    fun main(arguments: Array<String>) {
        verifySourcePolicy()
        verifyDependencyPolicy()
        RuntimePolicyChecks.verify()

        val root = Files.createTempDirectory("pixzel-boundary-fixtures").toRealPath()
        check(root.fileName.toString().startsWith("pixzel-boundary-fixtures"))
        try {
            ClassPolicyChecks.compileFixtures(root)
            ClassPolicyChecks.verifyClasses(root)
            ExplicitFileChecks.verify(root)
        } finally {
            // Only delete the isolated temporary directory created by this invocation.
            Files.walk(root).use { paths ->
                paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
            }
        }

        if (arguments.isNotEmpty()) {
            verifyLiveSources(Path.of(arguments.single()))
        }
    }

    private fun verifySourcePolicy() {
        val safe = """
            package pixzel.arc.graphics
            // org.lwjgl.opengl.GL11
            /* nested /* org.lwjgl */ comment */
            import arc.graphics.RenderContext
            val note = "Mentioning org.lwjgl.opengl.GL11 in documentation."
        """.trimIndent()
        check(SourceBoundary.violations(safe, BoundaryRole.ADAPTER).isEmpty())
        check(SourceBoundary.violations("  import org.lwjgl.opengl.GL11 as Native", BoundaryRole.ADAPTER).isNotEmpty())
        check(SourceBoundary.violations("val bad: org /* comment */ . lwjgl . Thing", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("import org.lwjgl.*", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("import arc.*", BoundaryRole.INDEPENDENT).isNotEmpty())
        check(SourceBoundary.violations("import com.sun.jna.Native", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("import oshi.SystemInfo", BoundaryRole.DEMO) == setOf("oshi.SystemInfo"))
        for (role in BoundaryRole.entries) {
            check(SourceBoundary.violations("import oshi.*", role) == setOf("oshi.*"))
        }
        check(SourceBoundary.violations("import sample.oshi.SystemInfo", BoundaryRole.DEMO).isEmpty())
        check(SourceBoundary.violations("import arc.gl.OpenGL", BoundaryRole.ADAPTER).isNotEmpty())
        check(SourceBoundary.violations("import arc.gl.OpenGL\nfun select() = graphics(OpenGL)", BoundaryRole.DEMO).isEmpty())
        check(SourceBoundary.violations("import arc.gl.OpenGL as Driver\nval leak = Driver", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("typealias Leak = arc.gl.OpenGL", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("import arc.gl.OpenGLInternal", BoundaryRole.DEMO).isNotEmpty())
        check(SourceBoundary.violations("import arc.graphics.RenderContext", BoundaryRole.INDEPENDENT).isNotEmpty())
        check(SourceBoundary.violations("import java.awt.image.BufferedImage", BoundaryRole.SOFTWARE_FIXTURE).isEmpty())
        check(SourceBoundary.violations("import java.awt.image.BufferedImage", BoundaryRole.INDEPENDENT).isNotEmpty())
        val conditional = "import arc.gl.OpenGL\nimport arc.vk.Vulkan\nfun select(v: Boolean) = graphics(if (v) Vulkan else OpenGL)"
        check(SourceBoundary.violations(conditional, BoundaryRole.DEMO).isEmpty())
        check(SourceBoundary.violations(conditional.replace("graphics(", "cache("), BoundaryRole.DEMO).isNotEmpty())

        val font = "import arc.font.NativeFontProvider\nval provider = NativeFontProvider.of()"
        check(SourceBoundary.violations(font, BoundaryRole.ADAPTER_TEST).isEmpty())
        check(SourceBoundary.violations("import arc.font.NativeFontProvider", BoundaryRole.ADAPTER).isNotEmpty())
    }

    private fun verifyDependencyPolicy() {
        check(BoundaryRole.INDEPENDENT.rejectsDependency("arc.engine", "arc-core"))
        check(!BoundaryRole.ADAPTER.rejectsDependency("arc.engine", "arc-core-desktop"))
        check(BoundaryRole.ADAPTER.rejectsDependency("arc.engine", "arc-opengl"))
        check(BoundaryRole.ADAPTER.rejectsDependency("arc.engine", "arc-font-native"))
        check(!BoundaryRole.ADAPTER_TEST.rejectsDependency("arc.engine", "arc-font-native-desktop"))
        check(!BoundaryRole.DEMO.rejectsDependency("arc.engine", "arc-vulkan"))
        check(BoundaryRole.DEMO.rejectsDependency("org.lwjgl", "lwjgl-opengl"))
        check(BoundaryRole.DEMO.rejectsDependency("net.java.dev.jna", "jna"))
        check(BoundaryRole.DEMO.rejectsDependency("com.github.oshi", "oshi-core"))
        check(BoundaryRole.DEMO.rejectsDependency("com.github.oshi", "oshi-common"))
        check(BoundaryRole.DEMO.rejectsDependency("org.lwjgl.subgroup", "future-native"))
        check(!BoundaryRole.DEMO.rejectsDependency("org.lwjglsomething", "unrelated"))
        check(BoundaryRole.DEMO.rejectsDependency("arc.engine", "arc-unknown-backend"))
    }

    private fun verifyLiveSources(root: Path) {
        val modules = listOf("pixzel-core", "pixzel-common", "pixzel-test", "pixzel-samples", "pixzel-arc", "pixzel-demo")
        var count = 0

        for (module in modules) {
            for (set in listOf("main", "test")) {
                val role = BoundaryRole.forSourceSet(module, set == "test")
                // The standalone smoke pass covers the current six modules' default language roots.
                // Gradle uses the configured compilation/source-set inputs, including generated code.
                for (language in listOf("java", "kotlin")) {
                    val rootDirectory = root.resolve("$module/src/$set/$language").toFile()
                    for (file in rootDirectory.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java") }) {
                        val forbidden = SourceBoundary.violations(file.readText(), role)
                        check(forbidden.isEmpty()) { "Forbidden references in $file: $forbidden" }
                        count++
                    }
                }
            }
        }

        check(count > 0) { "No live source files checked" }
        System.out.println("Source controls and $count active source files passed.")
    }
}
