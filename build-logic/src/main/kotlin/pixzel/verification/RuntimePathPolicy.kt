package pixzel.verification

/**
 * Checks every selected path, including a shared artifact reached through different native owners.
 */
internal object RuntimePathPolicy {

    fun <T : Any> verify(
        root: T,
        role: BoundaryRole,
        identity: (T) -> NodeIdentity,
        coordinate: (T) -> Pair<String, String>?,
        children: (T) -> Iterable<T>,
    ) {
        val pending = ArrayDeque<Pair<T, RuntimeNativeEdges.Route>>()
        val visited = mutableSetOf<Pair<Any, RuntimeNativeEdges.Route>>()
        pending.add(root to RuntimeNativeEdges.Route.NONE)

        while (pending.isNotEmpty()) {
            val (component, route) = pending.removeFirst()
            val key = identity(component)
            if (!visited.add(key.value to route)) {
                continue
            }

            val parent = coordinate(component)
            for (selected in children(component)) {
                val child = coordinate(selected)
                val next = RuntimeNativeEdges.follow(parent, child, route)
                if (child != null) {
                    check(!role.rejectsDependency(child.first, child.second) || next.isNative) {
                        "Forbidden runtime edge: ${key.label} -> ${identity(selected).label}"
                    }
                }

                pending.add(selected to next)
            }
        }
    }

    data class NodeIdentity(val value: Any, val label: String)
}
