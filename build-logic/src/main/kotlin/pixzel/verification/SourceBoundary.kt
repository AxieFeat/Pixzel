package pixzel.verification

/**
 * Finds real qualified references, not documentation and ordinary quoted prose.
 * The compiled-class check also reaches expressions inside Kotlin string templates.
 */
internal object SourceBoundary {

    private val reference = Regex("""(?<![\w.])(?:arc|org|com|java|javax|oshi)(?:\s*\.\s*[\w]+)+""")

    private val rootWildcard = Regex("""(?m)^\s*import\s+(arc|oshi)\s*\.\s*\*""")

    fun violations(source: String, role: BoundaryRole): Set<String> {
        val bootstrap = BootstrapSourceChecks.analyze(maskNonCode(source), role)
        val code = bootstrap.remaining
        val violations = reference.findAll(code).map { match -> match.value.filterNot(Char::isWhitespace) }
            .filter(role::rejectsType)
            .toMutableSet()

        violations.addAll(bootstrap.violations)
        for (match in rootWildcard.findAll(code)) {
            val name = match.groupValues[1]
            if (role.rejectsType(name)) {
                violations.add("$name.*")
            }
        }

        return violations
    }

    private fun maskNonCode(source: String): String {
        val result = StringBuilder(source.length)
        var index = 0

        while (index < source.length) {
            val end = when {
                source.startsWith("//", index) -> source.indexOf('\n', index).let { if (it < 0) source.length else it }
                source.startsWith("/*", index) -> blockCommentEnd(source, index)
                source.startsWith("\"\"\"", index) -> rawStringEnd(source, index)
                source[index] == '"' || source[index] == '\'' -> quotedEnd(source, index)
                else -> index
            }

            if (end > index) {
                repeat(end - index) { result.append(' ') }
                index = end
            } else {
                // Kotlin escaped identifiers still denote the same package and class.
                if (source[index] != '`') result.append(source[index])
                index++
            }
        }

        return result.toString()
    }

    private fun blockCommentEnd(source: String, start: Int): Int {
        var depth = 1
        var index = start + 2
        while (index < source.length && depth > 0) {
            when {
                source.startsWith("/*", index) -> {
                    depth++
                    index += 2
                }
                source.startsWith("*/", index) -> {
                    depth--
                    index += 2
                }
                else -> {
                    index++
                }
            }
        }

        return index
    }

    private fun rawStringEnd(source: String, start: Int): Int {
        val end = source.indexOf("\"\"\"", start + 3)
        return if (end < 0) source.length else end + 3
    }

    private fun quotedEnd(source: String, start: Int): Int {
        val quote = source[start]
        var index = start + 1
        while (index < source.length) {
            val current = source[index++]
            if (current == quote) return index
            if (current == '\\' && index < source.length) index++
        }

        return index
    }
}
