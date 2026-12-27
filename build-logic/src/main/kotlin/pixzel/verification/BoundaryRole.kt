package pixzel.verification

/**
 * Supported source-set roles; runtime-only engine internals do not change these roles.
 */
internal enum class BoundaryRole(private val arcModules: Set<String>, private val desktopImages: Boolean) {

    INDEPENDENT(emptySet(), false),
    SOFTWARE_FIXTURE(emptySet(), true),
    ADAPTER(setOf("arc-core", "arc-input-core", "arc-font-core", "arc-annotations"), false),
    ADAPTER_TEST(ADAPTER.arcModules + "arc-font-native", false),
    DEMO(
        ADAPTER.arcModules + setOf("arc-common", "arc-opengl", "arc-vulkan", "arc-glfw", "arc-input-common", "arc-font-native"),
        true,
    );

    fun rejectsType(name: String): Boolean {
        val normalized = name.replace('/', '.')

        if (NATIVE_PACKAGES.any { matchesPackage(normalized, it) }) return true
        if (!desktopImages && DESKTOP_IMAGE_PACKAGES.any { matchesPackage(normalized, it) }) return true
        if (normalized != "arc" && !normalized.startsWith("arc.")) return false
        if (arcModules.isEmpty()) return true
        if (allowsBootstrap(normalized)) return false

        return BACKEND_PACKAGES.any { matchesPackage(normalized, it) } ||
                BACKEND_TYPE_PREFIXES.any { normalized.startsWith(it) }
    }

    fun rejectsDependency(group: String?, module: String): Boolean {
        if (group == "arc.engine") return module.removeSuffix("-desktop") !in arcModules

        return group != null && NATIVE_GROUPS.any { group == it || group.startsWith("$it.") }
    }

    fun allowsBootstrap(name: String): Boolean = name in bootstraps()

    fun bootstraps(): Set<String> = when (this) {
        ADAPTER_TEST -> FONT_BOOTSTRAPS
        DEMO -> FONT_BOOTSTRAPS + DEMO_BOOTSTRAPS
        else -> emptySet()
    }

    private fun matchesPackage(name: String, prefix: String): Boolean = name == prefix.removeSuffix(".") || name.startsWith(prefix)

    companion object {

        private val NATIVE_PACKAGES = listOf("org.lwjgl.", "org.joml.", "org.lwjglx.", "com.sun.jna.", "oshi.")
        private val NATIVE_GROUPS = listOf("org.lwjgl", "org.joml", "org.lwjglx", "net.java.dev.jna", "com.github.oshi")
        private val DESKTOP_IMAGE_PACKAGES = listOf("java.awt.", "javax.swing.")
        private val FONT_BOOTSTRAPS = setOf(BootstrapTypes.FONT.binaryName)
        private val DEMO_BOOTSTRAPS = setOf(
            BootstrapTypes.OPEN_GL.binaryName,
            BootstrapTypes.VULKAN.binaryName,
            BootstrapTypes.GLFW.binaryName,
        )
        private val BACKEND_PACKAGES = listOf(
            "arc.gl.", "arc.gles.", "arc.vk.", "arc.d3d.", "arc.d3d11.", "arc.d3d12.",
            "arc.metal.", "arc.webgl.", "arc.webgpu.", "arc.window.glfw.", "arc.window.sdl.", "arc.window.egl.",
        )
        private val BACKEND_TYPE_PREFIXES = listOf(
            "arc.font.Native", "arc.font.Ft", "arc.font.Hb", "arc.input.Glfw", "arc.input.Sdl",
        )

        fun forSourceSet(module: String, test: Boolean): BoundaryRole = when (module) {
            "pixzel-core", "pixzel-common", "pixzel-samples" -> INDEPENDENT
            "pixzel-test" -> SOFTWARE_FIXTURE
            "pixzel-arc" -> if (test) ADAPTER_TEST else ADAPTER
            "pixzel-demo" -> DEMO
            else -> error("Unclassified Pixzel module: $module")
        }

        fun isBackendArtifact(module: String): Boolean = module.removeSuffix("-desktop") !in setOf(
            "arc-core", "arc-font-core", "arc-input-core", "arc-annotations", "arc-common", "arc-input-common",
        )

        fun isNativeLibraryType(name: String): Boolean = NATIVE_PACKAGES.any { name.startsWith(it) }
    }
}
