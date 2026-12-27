package pixzel.verification

import org.objectweb.asm.ClassReader
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Checks emitted consumer classes and explicitly introduced class files.
 */
internal object ConsumerClasses {

    private const val VERSION_PREFIX = "META-INF/versions/"
    private const val CLASS_SUFFIX = ".class"
    private const val VERSIONED_PATH_PARTS = 4
    private val nativeName = Regex("""(?:\.dll|\.dylib|\.jnilib|\.so(?:\.\d+)*)$""", RegexOption.IGNORE_CASE)

    fun verify(directories: Set<File>, role: BoundaryRole, backendClasses: Set<String>): Int {
        var count = 0

        for (root in directories.filter(File::isDirectory)) {
            for (file in root.walkTopDown().filter { it.isFile && it.extension == "class" }) {
                val forbidden = file.inputStream().use { stream -> violations(stream, role, backendClasses) }
                check(forbidden.isEmpty()) { "Forbidden JVM references in ${file.relativeTo(root)}: $forbidden" }
                count++
            }
        }

        return count
    }

    fun violations(stream: InputStream, role: BoundaryRole, backendClasses: Set<String>): Set<String> =
            violations(stream.readBytes(), role, backendClasses)

    fun verifyExplicitFile(file: File, role: BoundaryRole, backendClasses: Set<String> = emptySet()) {
        check(file.exists()) { "Declared file dependency does not exist: ${file.name}" }
        rejectNativeFile(file.name)

        if (file.isDirectory) {
            for (entry in file.walkTopDown().filter(File::isFile)) {
                rejectNativeFile(entry.name)
                if (entry.name.endsWith(CLASS_SUFFIX)) {
                    verifyFileClass(entry.readBytes(), role, backendClasses)
                }
            }
        } else if (file.name.endsWith(CLASS_SUFFIX)) {
            verifyFileClass(file.readBytes(), role, backendClasses)
        } else {
            // A file dependency has no module identity; its filename cannot prove its contents are safe.
            ZipFile(file).use { zip ->
                for (entry in zip.entries().asSequence().filterNot { it.isDirectory }) {
                    rejectNativeFile(entry.name)
                    if (entry.name.endsWith(CLASS_SUFFIX)) {
                        val bytes = zip.getInputStream(entry).use(InputStream::readBytes)
                        verifyFileClass(bytes, role, backendClasses)
                    }
                }
            }
        }
    }

    fun archiveClasses(file: File): Set<String> {
        if (file.isDirectory) {
            return file.walkTopDown().filter { it.isFile && it.extension == "class" }
                    .map { it.relativeTo(file).invariantSeparatorsPath }
                    .mapNotNull(::className)
                    .toSet()
        }
        if (!file.extension.equals("jar", ignoreCase = true)) {
            return emptySet()
        }

        return ZipFile(file).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.mapNotNull { className(it.name) }.toSet()
        }
    }

    private fun violations(bytes: ByteArray, role: BoundaryRole, backendClasses: Set<String>): Set<String> {
        val references = JvmReferences.read(bytes)

        return references.filter { name ->
            if (role.allowsBootstrap(name)) {
                !BootstrapBytecode.permits(bytes, name)
            } else {
                role.rejectsType(name) || name in backendClasses
            }
        }.toSet()
    }

    private fun rejectNativeFile(name: String) {
        check(!nativeName.containsMatchIn(name)) { "Direct native file dependency: $name" }
    }

    private fun verifyFileClass(bytes: ByteArray, role: BoundaryRole, backendClasses: Set<String>) {
        val name = ClassReader(bytes).className.replace('/', '.')
        check(!name.startsWith("arc.")) { "Use a classified Arc module instead of an uncoordinated class: $name" }

        val forbidden = violations(bytes, role, backendClasses)
        check(forbidden.isEmpty()) { "Forbidden references in declared file dependency $name: $forbidden" }
    }

    private fun className(path: String): String? {
        if (!path.endsWith(CLASS_SUFFIX)) {
            return null
        }

        // Versioned entries have the same binary identity as their base class.
        val normalized = if (path.startsWith(VERSION_PREFIX)) path.split('/', limit = VERSIONED_PATH_PARTS).last() else path

        return normalized.removeSuffix(CLASS_SUFFIX).replace('/', '.')
    }
}
