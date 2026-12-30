package pixzel

import pixzel.graphics.FrameInfo
import pixzel.platform.HostMetrics
import pixzel.surface.Size

/**
 * Owner-confined viewport observations and the geometry actually placed by the UI.
 * Frame and input scopes share the actual layout budget; layout can only rederive the local scales.
 */
internal class UiViewportOwner(private val ui: SimpleUi) {

    private var selected: UiViewport? = null
    private var placed: UiViewport? = null
    var frameActive = false
    var inputActive = false
        private set
    private val observationActive get() = frameActive || inputActive || ui.layingOut
    val drawable get() = selected?.host?.drawable == true
    val placedScale: Float? get() = placed?.scale
    val coherentScale: Float?
        get() = placedScale.takeUnless { ui.layoutDirty || ui.layingOut || placed != selected }
    val current: UiViewport
        get() = if (observationActive) checkNotNull(selected) else UiViewport(ui.host.metrics, ui.settings)
    val selectedTextScale: Float
        get() = if (observationActive) checkNotNull(selected).textScale else ui.settings.textScale

    /**
     * Direct queries outside a latched frame or delivered event sample fresh metrics.
     */
    fun query(): Boolean {
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.layingOut) return false
        if (!observationActive) {
            if (!ui.inFrame) ui.layoutPasses = 0
            capture(ui.host.metrics)
        }

        return settle()
    }

    /**
     * Admit ordered delivery only outside placement and painting, before input state or handlers can change.
     */
    fun beginInput() {
        check(!inputActive) { "Recursive input viewport observation" }
        check(!ui.layingOut && !ui.painting) { "Input delivery is not allowed during layout or paint" }
        inputActive = true
        if (!ui.inFrame) ui.layoutPasses = 0
    }

    /**
     * Capture fresh geometry within the admitted delivery's observation boundary.
     * A non-drawable host retains its observation but cannot place geometry for positional routing.
     */
    fun prepareInput(): Boolean {
        check(inputActive)
        if (ui.lifecycle == UiLifecycle.CLOSED) return false
        capture(ui.host.metrics)

        return drawable && settle()
    }

    /**
     * End the explicit observation after all ordered input callbacks, even on failure.
     */
    fun finishInput() {
        inputActive = false
    }

    /**
     * Store the exact fresh values only after their local padding/configuration has been installed.
     */
    fun capture(metrics: HostMetrics) {
        if (ui.lifecycle == UiLifecycle.CLOSED) return
        val next = UiViewport(metrics, ui.settings)
        if (selected != next) {
            ui.root.layout.padding = next.padding
            ui.layoutDirty = true
        }
        selected = next
    }

    /**
     * Settle only the selected host observation, including local invalidations from input callbacks.
     */
    fun settle(): Boolean {
        while (ui.lifecycle != UiLifecycle.CLOSED && !ui.layingOut) {
            val captured = selected ?: return false
            if (!captured.matches(ui.settings)) capture(captured.host)
            val view = selected ?: return false
            if (!ui.layoutDirty && placed == view) return true
            ui.performLayout(view)
            if (ui.lifecycle == UiLifecycle.CLOSED) return false
            if (!ui.layoutDirty && selected == view && view.matches(ui.settings)) {
                placed = view

                return true
            }
        }

        return false
    }

    /**
     * Confirm exact placed values and final fresh host/scales before constructing the frame.
     * The caller separately checks dirty layout and renderer generation.
     */
    fun frame(fresh: HostMetrics, settings: UiSettings, rootSize: Size): FrameInfo? {
        val view = selected ?: return null
        val coherentPlacement = placed == view && view.logicalSize == rootSize
        if (!coherentPlacement) return null
        if (view.host != fresh || !view.matches(settings) || !view.host.drawable) return null

        return view.frame()
    }
}
