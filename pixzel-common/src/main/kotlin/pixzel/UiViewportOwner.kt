package pixzel

import pixzel.graphics.FrameInfo
import pixzel.platform.HostMetrics
import pixzel.surface.Size

/**
 * Retains one selected immutable observation and the viewport actually placed by the UI owner.
 * The caller alone samples the host at input/frame boundaries; layout can only rederive the local scale.
 */
internal class UiViewportOwner {

    var selected: UiViewport? = null
        private set

    var placed: UiViewport? = null
        private set

    /**
     * Store the exact fresh values only after their local padding/configuration has been installed.
     */
    fun select(next: UiViewport) {
        selected = next
    }

    /**
     * Record actual successful placement of the selected viewport, not a pending measurement.
     */
    fun commit(expected: UiViewport) {
        check(expected == selected)
        placed = expected
    }

    /**
     * Confirm exact placed values and final fresh host/scale before constructing the frame.
     * The caller separately checks dirty layout and renderer generation.
     */
    fun frame(fresh: HostMetrics, settings: UiSettings, rootSize: Size): FrameInfo? {
        val view = selected ?: return null
        if (placed != view || view.host != fresh || !view.matches(settings) || view.logicalSize != rootSize || !view.host.drawable) return null

        return view.frame()
    }
}
