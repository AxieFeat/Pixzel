package pixzel

import pixzel.graphics.FrameInfo
import pixzel.platform.HostMetrics
import pixzel.surface.Insets
import pixzel.surface.Rect
import pixzel.surface.Size
import pixzel.surface.Vec2

/**
 * One detached host observation and independently selected local scales used together for geometry.
 * No getter consults a newer window or framebuffer observation.
 *
 * @property host Captured immutable logical/framebuffer/safe-area metrics.
 * @property scale Locally selected positive UI scale.
 * @property textScale Locally selected positive text scale for this layout pass.
 */
internal data class UiViewport(val host: HostMetrics, val scale: Float, val textScale: Float) {

    val logicalSize = Size(host.logicalSize.width / scale, host.logicalSize.height / scale)
    val padding = Insets(
        host.safeInsets.left / scale,
        host.safeInsets.top / scale,
        host.safeInsets.right / scale,
        host.safeInsets.bottom / scale
    )

    val safeArea = padding.inset(Rect(0f, 0f, logicalSize.width, logicalSize.height))

    /**
     * Capture both local scales from one immutable settings value.
     */
    constructor(host: HostMetrics, settings: UiSettings) : this(host, settings.uiScale, settings.textScale)

    /**
     * Check whether the current local scales still match this selected pass.
     */
    fun matches(settings: UiSettings): Boolean = scale == settings.uiScale && textScale == settings.textScale

    /**
     * Describes a draw against this exact measured viewport, never an independently sampled size.
     */
    fun frame(): FrameInfo = FrameInfo(
        logicalSize,
        host.framebufferSize,
        Vec2(host.framebufferSize.width / logicalSize.width, host.framebufferSize.height / logicalSize.height),
        host.generation
    )
}


/**
 * Built-in component geometry shares the owner's selected observation during layout, event delivery and frame work.
 * Independently implemented Ui instances retain their own sampling contract.
 */
internal fun Ui.currentViewport(): UiViewport =
    if (this is SimpleUi) viewport.current else UiViewport(host.metrics, settings)

/**
 * Convert actual placed geometry back into host units, such as for an IME caret.
 */
internal fun Ui.placedViewportScale(): Float? = if (this is SimpleUi) viewport.coherentScale else settings.uiScale

/**
 * Text measurement, preparation and field shaping use the selected layout pass's scale.
 */
internal fun Ui.selectedTextScale(): Float = if (this is SimpleUi) viewport.selectedTextScale else settings.textScale
