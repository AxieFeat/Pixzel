package pixzel.verification

/**
 * Describes native runtime edges exposed by the selected Arc desktop variants.
 * Crossing an unrelated dependency ends ownership; sharing a node never grants another route access.
 */
internal object RuntimeNativeEdges {

    private const val ARC_GROUP = "arc.engine"
    private const val LWJGL_GROUP = "org.lwjgl"
    private const val JNA_GROUP = "net.java.dev.jna"
    private const val LWJGL_CORE = "lwjgl"
    private const val JNA_CORE = "jna-jpms"
    private const val JNA_PLATFORM = "jna-platform-jpms"

    private val CORE_BINDING = LWJGL_GROUP to LWJGL_CORE
    private val CORE_JNA = JNA_GROUP to JNA_CORE
    private val PLATFORM_JNA = JNA_GROUP to JNA_PLATFORM
    private val JNA_ARTIFACTS = setOf(CORE_JNA, PLATFORM_JNA)
    private val OSHI_CORE = "com.github.oshi" to "oshi-core"
    private val OSHI_COMMON = "com.github.oshi" to "oshi-common"
    private val ARC_BINDINGS = mapOf(
        "arc-common" to setOf(LWJGL_CORE, "lwjgl-stb"),
        "arc-glfw" to setOf("lwjgl-glfw"),
        "arc-opengl" to setOf("lwjgl-opengl"),
        "arc-vulkan" to setOf("lwjgl-vulkan", "lwjgl-shaderc", "lwjgl-vma"),
        "arc-font-native" to setOf(LWJGL_CORE, "lwjgl-freetype", "lwjgl-harfbuzz"),
    )

    fun follow(parent: Pair<String, String>?, child: Pair<String, String>?, route: Route): Route {
        if (parent == null || child == null) {
            return Route.NONE
        }

        if (parent.first == ARC_GROUP) {
            return arcChild(parent.second.removeSuffix("-desktop"), child)
        }

        // The extra state prevents an independent dependency on OSHI or an LWJGL binding from borrowing Arc's rights.
        return when (route) {
            Route.NONE -> Route.NONE
            Route.LWJGL -> if (parent.first == LWJGL_GROUP && child == CORE_BINDING) Route.LWJGL else Route.NONE
            Route.OSHI -> oshiChild(parent, child)
            Route.JNA -> if (parent == PLATFORM_JNA && child == CORE_JNA) Route.JNA else Route.NONE
        }
    }

    private fun arcChild(module: String, child: Pair<String, String>): Route {
        if (module == "arc-common" && child == OSHI_CORE) return Route.OSHI
        if (child.first == LWJGL_GROUP && child.second in ARC_BINDINGS[module].orEmpty()) return Route.LWJGL

        return Route.NONE
    }

    private fun oshiChild(parent: Pair<String, String>, child: Pair<String, String>): Route {
        if (parent != OSHI_CORE) return Route.NONE
        if (child == OSHI_COMMON) return Route.OSHI

        return if (child in JNA_ARTIFACTS) Route.JNA else Route.NONE
    }

    enum class Route(val isNative: Boolean) {

        NONE(false),
        OSHI(true),
        LWJGL(true),
        JNA(true),
    }
}
