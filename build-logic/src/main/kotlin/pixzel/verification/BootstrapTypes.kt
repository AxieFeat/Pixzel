package pixzel.verification

/**
 * Public backend singletons selectable by the desktop demo or the adapter's font tests.
 * The permitted operation consumes a concrete singleton and exposes only a neutral contract.
 */
internal enum class BootstrapTypes(val binaryName: String, val operation: String, val contract: String) {

    OPEN_GL("arc.gl.OpenGL", "graphics", "arc/graphics/GraphicsDriver"),
    VULKAN("arc.vk.Vulkan", "graphics", "arc/graphics/GraphicsDriver"),
    GLFW("arc.window.glfw.GLFW", "window", "arc/window/WindowDriver"),
    FONT("arc.font.NativeFontProvider", "of", "arc/font/FontProvider");

    val internalName = binaryName.replace('.', '/')
    val instanceDescriptor = "L$internalName;"

    companion object {

        private val byName = entries.associateBy(BootstrapTypes::binaryName)

        fun find(binaryName: String): BootstrapTypes = byName.getValue(binaryName)
    }
}
