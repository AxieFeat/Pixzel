package pixzel.verification

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode

/**
 * Uses ASM's class-file grammar for owners, signatures, annotations, frames, handles and bootstrap arguments.
 * Ordinary prose is not a class reference; exact reflective strings and descriptor literals are checked.
 */
internal object JvmReferences {

    private val binaryName = Regex("""[\w$]+(?:[./][\w$]+)+""")
    private val descriptor = Regex("""\[*L([\w$]+(?:/[\w$]+)+);""")

    fun read(bytes: ByteArray): Set<String> = collect { visitor -> ClassReader(bytes).accept(visitor, 0) }

    fun read(node: ClassNode): Set<String> = collect(node::accept)

    private fun collect(accept: (ClassVisitor) -> Unit): Set<String> {
        val collector = Collector()
        // The receiving visitor must accept method and annotation visits, or ASM skips their contents.
        accept(ClassRemapper(ClassNode(), collector))

        return collector.names
    }

    private class Collector : Remapper(Opcodes.ASM9) {

        val names = mutableSetOf<String>()

        override fun map(internalName: String): String {
            names.add(internalName.replace('/', '.'))

            return internalName
        }

        override fun mapValue(value: Any?): Any? {
            if (value is String) {
                if (binaryName.matches(value)) {
                    names.add(value.replace('/', '.'))
                } else {
                    val type = descriptor.matchEntire(value)?.groupValues?.get(1)
                    if (type != null) {
                        names.add(type.replace('/', '.'))
                    }
                }
            }

            return super.mapValue(value)
        }
    }
}
