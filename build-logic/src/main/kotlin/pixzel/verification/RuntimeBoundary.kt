package pixzel.verification

import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.artifacts.result.ResolvedVariantResult

/**
 * Resolves the selected runtime variants and rejects undeclared native routes.
 */
internal object RuntimeBoundary {

    fun verify(configuration: Configuration, role: BoundaryRole) {
        val result = configuration.incoming.resolutionResult
        val root = Selection(result.rootComponent.get(), result.rootVariant.get())

        RuntimePathPolicy.verify(root, role, ::identity, ::coordinate, ::children)
    }

    private fun identity(selection: Selection): RuntimePathPolicy.NodeIdentity = RuntimePathPolicy.NodeIdentity(
        selection.variant,
        "${selection.component.id.displayName} [${selection.variant.displayName}]",
    )

    private fun coordinate(selection: Selection): Pair<String, String>? {
        val id = selection.component.id

        return if (id is ModuleComponentIdentifier) id.group to id.module else null
    }

    private fun children(selection: Selection): List<Selection> {
        val selected = mutableListOf<Selection>()
        // A component may expose different runtime dependencies in different selected variants.
        for (edge in selection.component.getDependenciesForVariant(selection.variant)) {
            check(edge is ResolvedDependencyResult) {
                "Unresolved runtime edge: ${edge.requested.displayName} from ${selection.component.id.displayName}"
            }
            if (!edge.isConstraint) {
                selected.add(Selection(edge.selected, edge.resolvedVariant))
            }
        }

        return selected
    }

    private class Selection(val component: ResolvedComponentResult, val variant: ResolvedVariantResult)
}
