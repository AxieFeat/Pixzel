package bootstrap

import arc.DriverConfiguration
import arc.gl.OpenGL
import arc.vk.Vulkan

internal object SelectDriver {

    fun select(configuration: DriverConfiguration, vulkan: Boolean) {
        configuration.graphics(if (vulkan) Vulkan else OpenGL)
    }
}
