package bootstrap

import arc.gl.OpenGL
import arc.graphics.GraphicsDriver
import arc.vk.Vulkan

internal object ReturnDriver {

    fun select(vulkan: Boolean): GraphicsDriver = if (vulkan) Vulkan else OpenGL
}
