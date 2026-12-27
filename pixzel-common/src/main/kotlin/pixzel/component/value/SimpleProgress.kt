package pixzel.component.value

import pixzel.Ui
import pixzel.component.Element
import pixzel.component.Painter
import pixzel.component.Progress
import pixzel.component.Role
import pixzel.component.Semantics
import pixzel.component.Visibility
import pixzel.graphics.RoundedRectangle
import pixzel.graphics.Solid
import pixzel.graphics.rgba
import pixzel.layout.unit.dp
import pixzel.surface.Rect
import kotlin.time.Duration
import kotlin.time.DurationUnit

internal class SimpleProgress(id: String) : SimpleRangedElement(id), Progress {

    private var phaseSeconds = INITIAL_PHASE

    override var indeterminate: Boolean = false
        set(value) {
            if (field == value) return

            invalidate()
            field = value
            phaseSeconds = INITIAL_PHASE
            setInteractionState(state.copy(indeterminate = value))
            refreshSemantics()
        }

    init {
        layout.width = WIDTH.dp
        layout.height = HEIGHT.dp
        semantics = Semantics(role = Role.PROGRESS, value = value.toString())

        background = Painter { canvas, context ->
            val bounds = context.bounds
            canvas.fill(RoundedRectangle(RADIUS), bounds, Solid(TRACK_COLOR.rgba))

            val width = bounds.width * if (indeterminate) INDETERMINATE_FRACTION else fraction
            val left = indicatorOffset(bounds.width - width)
            canvas.fill(RoundedRectangle(RADIUS), Rect(left, ORIGIN, width, bounds.height), Solid(FILL_COLOR.rgba))
        }
    }

    override fun update(delta: Duration): Boolean {
        val isAnimated = indeterminate && enabled && visibility == Visibility.VISIBLE
        if (!isAnimated || ui?.settings?.isReducedMotion == true) return false
        require(delta.isFinite() && !delta.isNegative())
        if (delta == Duration.ZERO) return false

        phaseSeconds = (phaseSeconds + delta.toDouble(DurationUnit.SECONDS)) % PERIOD_SECONDS

        return true
    }

    override fun attach(parent: Element?, ui: Ui?) {
        if (ui == null) {
            phaseSeconds = INITIAL_PHASE
        }

        super.attach(parent, ui)
    }

    override fun refreshSemantics() {
        semantics = semantics.copy(value = if (indeterminate) INDETERMINATE_LABEL else value.toString())
    }

    private fun indicatorOffset(travel: Float): Float {
        if (!indeterminate) return ORIGIN
        if (ui?.settings?.isReducedMotion == true) return travel * CENTER_FRACTION

        return (phaseSeconds / PERIOD_SECONDS).toFloat() * travel
    }

    private companion object {

        const val WIDTH = 200
        const val HEIGHT = 12
        const val RADIUS = 6f
        const val ORIGIN = 0f
        const val CENTER_FRACTION = .5f
        const val INITIAL_PHASE = 0.0
        const val INDETERMINATE_FRACTION = .3f
        const val PERIOD_SECONDS = 1.6
        const val TRACK_COLOR = 0x303947FF
        const val FILL_COLOR = 0x658EF4FF
        const val INDETERMINATE_LABEL = "indeterminate"
    }
}
