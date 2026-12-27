package bootstrap

import arc.gl.OpenGL
import arc.graphics.GraphicsDriver
import arc.vk.Vulkan

internal class StoreDriver {

    private var selected: GraphicsDriver? = null

    fun store(vulkan: Boolean) {
        selected = if (vulkan) Vulkan else OpenGL
    }
}
