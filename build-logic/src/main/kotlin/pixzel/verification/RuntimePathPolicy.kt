package pixzel.verification

/**
 * Checks every selected path, including a shared artifact reached through different native owners.
 */
internal object RuntimePathPolicy {

    fun <T : Any> verify(
        root: T,
        role: BoundaryRole,
        identity: (T) -> Any,
        coordinate: (T) -> Pair<String, String>?,
        describe: (T) -> String = { node -> identity(node).toString() },
        children: (T) -> Iterable<T>,
    ) {
        val pending = ArrayDeque<Pair<T, RuntimeNativeEdges.Route>>()
        val visited = mutableSetOf<Pair<Any, RuntimeNativeEdges.Route>>()
        pending.add(root to RuntimeNativeEdges.Route.NONE)

        while (pending.isNotEmpty()) {
            val (component, route) = pending.removeFirst()
            if (!visited.add(identity(component) to route)) {
                continue
            }

            val parent = coordinate(component)
            for (selected in children(component)) {
                val child = coordinate(selected)
                val next = RuntimeNativeEdges.follow(parent, child, route)
                if (child != null) {
                    check(!role.rejectsDependency(child.first, child.second) || next.isNative) {
                        "Forbidden runtime edge: ${describe(component)} -> ${describe(selected)}"
                    }
                }

                pending.add(selected to next)
            }
        }
    }
}
