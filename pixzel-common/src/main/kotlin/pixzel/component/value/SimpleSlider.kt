package pixzel.component.value

import pixzel.Ui
import pixzel.component.Element
import pixzel.component.PaintContext
import pixzel.component.Painter
import pixzel.component.Role
import pixzel.component.Semantics
import pixzel.component.Slider
import pixzel.graphics.Canvas
import pixzel.graphics.Color
import pixzel.graphics.Ellipse
import pixzel.graphics.RoundedRectangle
import pixzel.graphics.Solid
import pixzel.graphics.rgba
import pixzel.input.InputBehavior
import pixzel.input.Key
import pixzel.input.KeyAction
import pixzel.input.KeyEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.PointerPolicy
import pixzel.input.RoutedEvent
import pixzel.layout.unit.dp
import pixzel.surface.Rect
import pixzel.surface.Vec2

internal class SimpleSlider(id: String) : SimpleRangedElement(id), Slider {

    private var draggingPointer: Int? = null

    init {
        layout.width = WIDTH.dp
        layout.height = HEIGHT.dp
        pointerPolicy = PointerPolicy.AUTO
        focusable = true
        semantics = Semantics(
            role = Role.SLIDER,
            value = value.toString(),
            actions = mapOf(INCREMENT_ACTION to { moveWhenEnabled(increment) }, DECREMENT_ACTION to { moveWhenEnabled(-increment) }),
        )

        behavior = InputBehavior { _, event ->
            when (val input = event.event) {
                is PointerEvent -> handlePointer(event, input)
                is KeyEvent -> handleKey(event, input)
            }
        }
        background = Painter(::paintTrack)
    }

    override fun attach(parent: Element?, ui: Ui?) {
        if (ui == null && draggingPointer != null) {
            stopDrag()
        }

        super.attach(parent, ui)
    }

    private fun moveWhenEnabled(delta: Double) {
        if (enabled && !isDisposed) {
            moveValue(delta)
        }
    }

    private fun handlePointer(event: RoutedEvent, input: PointerEvent) {
        when (input.action) {
            PointerAction.DOWN -> {
                if (input.button != PRIMARY_BUTTON || draggingPointer != null) return

                draggingPointer = input.pointerId
                setInteractionState(state.copy(pressed = true, dragging = true))
                ui?.focus?.request(this, false)
                event.capturePointer()
                pointerValue(event.localPosition)
            }
            PointerAction.MOVE -> {
                if (draggingPointer != input.pointerId) return

                pointerValue(event.localPosition)
            }
            PointerAction.UP -> {
                if (draggingPointer != input.pointerId || input.button != PRIMARY_BUTTON) return

                pointerValue(event.localPosition)
                stopDrag()
            }
            PointerAction.CANCEL -> {
                if (draggingPointer != input.pointerId) return

                stopDrag()
            }
            PointerAction.ENTER, PointerAction.LEAVE -> {
                return
            }
        }

        event.consume()
    }

    private fun handleKey(event: RoutedEvent, input: KeyEvent) {
        if (input.key !in CONTROL_KEYS) return

        if (input.action != KeyAction.UP) {
            when (input.key) {
                Key.LEFT, Key.DOWN -> moveValue(-increment)
                Key.RIGHT, Key.UP -> moveValue(increment)
                Key.HOME -> value = min
                Key.END -> value = max
                else -> return
            }
        }

        event.consume()
    }

    private fun paintTrack(canvas: Canvas, context: PaintContext) {
        val bounds = context.bounds
        val track = Rect(TRACK_PADDING, (bounds.height - TRACK_HEIGHT) * HALF, trackWidth(bounds.width), TRACK_HEIGHT)
        val filled = Rect(track.x, track.y, track.width * fraction, track.height)
        canvas.fill(RoundedRectangle(TRACK_RADIUS), track, Solid(TRACK_COLOR.rgba))
        canvas.fill(RoundedRectangle(TRACK_RADIUS), filled, Solid(FILL_COLOR.rgba))

        val center = track.x + track.width * fraction
        val knob = Rect(center - KNOB_RADIUS, bounds.height * HALF - KNOB_RADIUS, KNOB_DIAMETER, KNOB_DIAMETER)
        canvas.fill(Ellipse, knob, Solid(if (context.state.disabled) DISABLED_COLOR.rgba else Color.WHITE))
        if (state.focusVisible) {
            canvas.stroke(RoundedRectangle(FOCUS_RADIUS), bounds, Solid(FOCUS_COLOR.rgba), FOCUS_STROKE)
        }
    }

    private fun trackWidth(width: Float): Float = (width - TRACK_INSET).coerceAtLeast(ORIGIN)

    private fun pointerValue(position: Vec2?) {
        if (position == null) return

        val width = trackWidth(surface.bounds.width)
        setFraction(if (width == ORIGIN) ORIGIN else (position.x - TRACK_PADDING) / width)
    }

    private fun stopDrag() {
        draggingPointer = null
        setInteractionState(state.copy(pressed = false, dragging = false))
    }

    private companion object {

        const val WIDTH = 200
        const val HEIGHT = 32
        const val PRIMARY_BUTTON = 0
        const val ORIGIN = 0f
        const val HALF = .5f
        const val TRACK_PADDING = 8f
        const val TRACK_INSET = TRACK_PADDING + TRACK_PADDING
        const val TRACK_HEIGHT = 4f
        const val TRACK_RADIUS = 2f
        const val KNOB_RADIUS = 7f
        const val KNOB_DIAMETER = KNOB_RADIUS + KNOB_RADIUS
        const val FOCUS_RADIUS = 4f
        const val FOCUS_STROKE = 2f
        const val TRACK_COLOR = 0x3E4859FF
        const val FILL_COLOR = 0x658EF4FF
        const val DISABLED_COLOR = 0x777777FF
        const val FOCUS_COLOR = 0xFFDD66FF
        const val INCREMENT_ACTION = "increment"
        const val DECREMENT_ACTION = "decrement"
        val CONTROL_KEYS = setOf(Key.LEFT, Key.RIGHT, Key.UP, Key.DOWN, Key.HOME, Key.END)
    }
}
