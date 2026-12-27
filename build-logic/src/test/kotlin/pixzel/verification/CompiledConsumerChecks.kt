package pixzel.verification

import java.io.File

/**
 * Runs the policy on existing compiler output without creating a graphics context.
 */
object CompiledConsumerChecks {

    @JvmStatic
    fun main(arguments: Array<String>) {
        require(arguments.size >= 2) { "Pass the check mode and compiled class directory" }
        val root = File(arguments[1])
        if (arguments.first() == "bootstrap-controls") {
            verifyKotlinControls(root)

            return
        }

        check(arguments.first() == "demo") { "Expected demo or bootstrap-controls" }
        val owners = arguments.drop(2).flatMap { path -> ConsumerClasses.archiveClasses(File(path)) }.toSet()
        check(owners.isNotEmpty()) { "Provide the selected Arc backend artifacts" }

        val count = ConsumerClasses.verify(setOf(root), BoundaryRole.DEMO, owners)
        check(count > 0) { "No consumer classes found" }
        System.out.println("Verified $count emitted desktop demo/sample classes against ${owners.size} backend class names.")
    }

    private fun verifyKotlinControls(root: File) {
        val graphics = setOf("arc.gl.OpenGL", "arc.vk.Vulkan")
        val expected = mapOf("SelectDriver" to emptySet(), "StoreDriver" to graphics, "ReturnDriver" to graphics)

        for ((type, forbidden) in expected) {
            val file = root.resolve("bootstrap/$type.class")
            val actual = file.inputStream().use { ConsumerClasses.violations(it, BoundaryRole.DEMO, emptySet()) }
            check(actual == forbidden) { "$type: expected $forbidden, observed $actual" }
        }
        System.out.println("Pinned Kotlin conditional controls passed: immediate call accepted; stored and returned values rejected.")
    }
}
