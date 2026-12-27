package pixzel.verification

/**
 * Allows the imported backend selectors only in the documented bootstrap operations.
 */
internal object BootstrapSourceChecks {

    private val conditionalSelection = Regex(
        """\b(graphics|window)\s*\(\s*if\s*\(([^()]*)\)\s*([\w.]+)\s+else\s+([\w.]+)\s*\)"""
    )

    fun analyze(source: String, role: BoundaryRole): Result {
        // Preserve the predicate for checking: only rewrite the two argument positions.
        var remaining = conditionalSelection.replace(source) { match ->
            val groups = match.groupValues
            "if (${groups[2]}) ${groups[1]}(${groups[3]}) else ${groups[1]}(${groups[4]})"
        }
        val violations = linkedSetOf<String>()

        for (bootstrap in role.bootstraps()) {
            val qualified = bootstrap.split('.').joinToString("""[ \t]*\.[ \t]*""", transform = Regex::escape)
            val imported = Regex("""(?m)^[ \t]*import[ \t]+$qualified(?:[ \t]+as[ \t]+(\w+))?[ \t]*$""")
            val match = imported.find(remaining)
            val simple = match?.groupValues?.get(1)?.ifEmpty { bootstrap.substringAfterLast('.') }
            remaining = imported.replace(remaining, "")

            val name = if (simple == null) qualified else "(?:$qualified|${Regex.escape(simple)})"
            val allowed = when (bootstrap) {
                "arc.font.NativeFontProvider" -> """$name\s*\.\s*of\s*\(\s*\)"""
                "arc.window.glfw.GLFW" -> """\bwindow\s*\(\s*$name\s*\)"""
                else -> """\bgraphics\s*\(\s*$name\s*\)"""
            }
            remaining = Regex(allowed).replace(remaining, "").trimEnd()

            if (Regex("""(?<![\w.])$name(?!\w)""").containsMatchIn(remaining)) {
                violations.add("Bootstrap outside its public selection operation: $bootstrap")
            }
        }

        return Result(remaining, violations)
    }

    data class Result(val remaining: String, val violations: Set<String>)
}
