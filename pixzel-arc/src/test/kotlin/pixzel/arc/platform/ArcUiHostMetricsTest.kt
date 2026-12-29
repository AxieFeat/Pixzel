package pixzel.arc.platform

import arc.window.SafeArea
import arc.window.Window
import arc.window.WindowMetrics
import java.lang.reflect.Proxy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import pixzel.surface.Insets
import pixzel.surface.Size

class ArcUiHostMetricsTest {

    @Test
    fun `asymmetric safe area uses original logical units under nonuniform framebuffer scale`() {
        val window = WindowWitness(WindowMetrics(
            logicalWidth = 800, logicalHeight = 600, framebufferWidth = 1600, framebufferHeight = 900,
            scaleX = 2f, scaleY = 1.5f, focused = false, generation = 7L,
            safeArea = SafeArea(11.25f, 4.5f, 23.75f, 16f)
        ))
        val host = ArcUiHost.of(window.window)
        val metrics = host.metrics

        assertEquals(1, window.reads)
        assertEquals(Size(800f, 600f), metrics.logicalSize)
        assertEquals(Size(1600f, 900f), metrics.framebufferSize)
        assertEquals(Insets(11.25f, 4.5f, 23.75f, 16f), metrics.safeInsets)
        assertEquals(7L, metrics.generation)
        assertFalse(metrics.focused)
        assertFalse(metrics.minimized)
        assertTrue(metrics.drawable)
    }

    @Test
    fun `same adapter observes replaced and zero insets without modifying prior metrics`() {
        val first = SafeArea(12f, 23f, 34f, 45f)
        val window = WindowWitness(WindowMetrics(960, 540, 1920, 1080, generation = 1L, safeArea = first))
        val host = ArcUiHost.of(window.window)
        val original = host.metrics

        window.current = window.current.copy(generation = 2L, safeArea = SafeArea())
        val clear = host.metrics
        assertEquals(Insets.ZERO, clear.safeInsets)
        assertEquals(Insets(12f, 23f, 34f, 45f), original.safeInsets)
        assertEquals(2L, clear.generation)

        window.current = window.current.copy(generation = 3L, safeArea = SafeArea(top = 8.5f, right = 19f), minimized = true)
        val minimized = host.metrics
        assertEquals(Insets(top = 8.5f, right = 19f), minimized.safeInsets)
        assertEquals(3L, minimized.generation)
        assertTrue(minimized.minimized)
        assertFalse(minimized.drawable)
        assertEquals(3, window.reads)
    }

    // Only the public Window metrics port is needed; no native window, renderer or event backend is simulated.
    private class WindowWitness(var current: WindowMetrics) {

        var reads = 0
            private set

        val window = Proxy.newProxyInstance(Window::class.java.classLoader, arrayOf(Window::class.java)) { _, method, _ ->
            when (method.name) {
                "getMetrics" -> {
                    reads++
                    current
                }
                else -> error("Unexpected window method: ${method.name}")
            }
        } as Window
    }
}
