package pixzel.verification

import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode

/**
 * Removes only proven bootstrap references from an in-memory copy, then checks every remaining reference.
 * Fields, generic signatures, annotations, reflective constants and unrelated instructions still count.
 */
internal object BootstrapBytecode {

    private const val CONFIGURATION = "arc/DriverConfiguration"
    private const val SINGLETON_FIELD = "INSTANCE"

    fun permits(bytes: ByteArray, binaryName: String): Boolean {
        val type = BootstrapTypes.find(binaryName)
        val node = ClassNode()
        ClassReader(bytes).accept(node, 0)
        var used = false

        for (method in node.methods) {
            // Iterate a snapshot: only the discarded analysis tree is edited, never the consumer's class.
            for (field in method.instructions.toArray().filterIsInstance<FieldInsnNode>()) {
                if (removeSelection(field, method, type)) {
                    used = true
                }
            }
        }

        return used && binaryName !in JvmReferences.read(node)
    }

    private fun removeSelection(field: FieldInsnNode, method: MethodNode, type: BootstrapTypes): Boolean {
        if (!isInstance(field, type)) return false
        val call = selectorAfter(field, method, type) ?: return false

        method.instructions.remove(field)
        if (type == BootstrapTypes.FONT) {
            method.instructions.remove(call)
        }

        return true
    }

    private fun isInstance(field: FieldInsnNode, type: BootstrapTypes): Boolean =
            field.opcode == Opcodes.GETSTATIC && field.owner == type.internalName &&
                    field.name == SINGLETON_FIELD && field.desc == type.instanceDescriptor

    private fun selectorAfter(field: FieldInsnNode, method: MethodNode, type: BootstrapTypes): MethodInsnNode? {
        val first = nextInstruction(field) ?: return null
        if (type == BootstrapTypes.FONT) {
            return matchingCall(first, type.internalName, type.operation, "()L${type.contract};")
        }

        val target = valueTarget(first, method, type) ?: return null

        return matchingCall(target, CONFIGURATION, type.operation, "(L${type.contract};)V")
    }

    private fun valueTarget(first: AbstractInsnNode, method: MethodNode, type: BootstrapTypes): AbstractInsnNode? {
        var next = first
        // A conditional argument may cast to its neutral interface and jump forward to a shared call.
        // Neither opcode stores, duplicates or replaces the actual stack value.
        while (true) {
            if (next is TypeInsnNode && next.opcode == Opcodes.CHECKCAST && next.desc == type.contract) {
                next = nextInstruction(next) ?: return null
            } else if (next is JumpInsnNode && next.opcode == Opcodes.GOTO &&
                    method.instructions.indexOf(next.label) > method.instructions.indexOf(next)) {
                next = nextInstruction(next.label) ?: return null
            } else {
                break
            }
        }

        return next
    }

    private fun matchingCall(node: AbstractInsnNode, owner: String, operation: String, descriptor: String): MethodInsnNode? {
        if (node !is MethodInsnNode || node.opcode != Opcodes.INVOKEVIRTUAL) return null

        return if (node.owner == owner && node.name == operation && node.desc == descriptor) node else null
    }

    private fun nextInstruction(node: AbstractInsnNode): AbstractInsnNode? {
        var next = node.next
        while (next != null && next.opcode < 0) {
            next = next.next
        }

        return next
    }
}
