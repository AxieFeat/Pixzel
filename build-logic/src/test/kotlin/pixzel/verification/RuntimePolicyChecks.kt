package pixzel.verification

/**
 * Uses distinct routes to the exact same node, not merely two artifacts with similar names.
 */
internal object RuntimePolicyChecks {

    fun verify() {
        val core = Node("org.lwjgl", "lwjgl")
        val gl = Node("org.lwjgl", "lwjgl-opengl", listOf(core))
        val stb = Node("org.lwjgl", "lwjgl-stb", listOf(core))
        val jna = Node("net.java.dev.jna", "jna-jpms")
        val platform = Node("net.java.dev.jna", "jna-platform-jpms", listOf(jna))
        val oshiCommon = Node("com.github.oshi", "oshi-common")
        val oshi = Node("com.github.oshi", "oshi-core", listOf(oshiCommon, platform, jna))
        val common = arc("arc-common-desktop", stb, core, oshi)
        val allowed = arc("arc-opengl", common, gl)
        verifyRoot(allowed)

        rejectRoot(allowed, gl)
        rejectRoot(allowed, platform)
        rejectRoot(allowed, oshi)
        rejectRoot(Node("com.github.oshi", "oshi-core"))
        rejectRoot(allowed, oshiCommon)
        rejectRoot(arc("arc-core", Node("com.github.oshi", "oshi-core")))
        rejectRoot(arc("arc-core", core))
        rejectRoot(arc("arc-font-core", oshi))
        rejectRoot(arc("arc-common", gl))
        rejectRoot(arc("arc-opengl", Node("third.party", "shared", listOf(gl))))
        rejectRoot(arc("arc-glfw", Node("org.lwjgl", "future-native")))
        rejectRoot(arc("arc-common", Node("net.java.dev.jna", "jna-jpms")))
        rejectRoot(arc("arc-common", Node("com.github.oshi", "oshi-core", listOf(gl))))
        rejectRoot(arc("arc-core", arc("arc-unknown-backend", core)))
    }

    private fun arc(module: String, vararg children: Node): Node = Node("arc.engine", module, children.toList())

    private fun verifyRoot(vararg nodes: Node) {
        val root = Node("pixzel.engine", "demo", nodes.toList())
        RuntimePathPolicy.verify(root, BoundaryRole.DEMO, { node -> RuntimePathPolicy.NodeIdentity(node, node.toString()) },
            { node -> node.group to node.module }) { node ->
            node.children
        }
    }

    private fun rejectRoot(vararg nodes: Node) {
        val failure = runCatching { verifyRoot(*nodes) }.exceptionOrNull()
        check(failure is IllegalStateException && failure.message.orEmpty().startsWith("Forbidden runtime edge:")) {
            "Expected an ownership rejection for ${nodes.toList()}, got $failure"
        }
    }

    private class Node(val group: String, val module: String, val children: List<Node>) {

        constructor(group: String, module: String) : this(group, module, emptyList())

        override fun toString(): String = "$group:$module"
    }
}
