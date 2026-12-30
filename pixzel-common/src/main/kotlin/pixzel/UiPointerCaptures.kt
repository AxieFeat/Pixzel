package pixzel

import pixzel.component.Element
import pixzel.input.EventPhase
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.RoutedEvent
import pixzel.input.RoutingFlags
import pixzel.surface.Vec2

/**
 * Owns one pointer capture/button table and the mandatory cleanup of captured gestures.
 */
internal class UiPointerCaptures(private val ui: SimpleUi, private val pointer: UiPointerHover) {

    private val captures = mutableMapOf<Int, Element>()
    private val captureButtons = mutableMapOf<Int, Int>()
    val snapshot: Map<Int, Element> get() = captures.toMap()

    /**
     * Check whether this exact element owns a capture.
     */
    fun has(element: Element): Boolean = captures.containsValue(element)

    /**
     * Resolve an effective capture for this pointer, never a disposed or detached target.
     */
    fun target(pointerId: Int): Element? = captures[pointerId]?.takeIf(ui::effective)

    /**
     * Explicit owner-side release goes through the same cancellation route.
     */
    fun release(element: Element) {
        ui.assertMutable()
        cancel { it === element }
    }

    /**
     * Record the route's actual capture and exact button release after normal routing.
     */
    fun record(event: PointerEvent, flags: RoutingFlags) {
        flags.capture?.takeIf(ui::effective)?.let { target ->
            captures[event.pointerId] = target
            if (event.action == PointerAction.DOWN) captureButtons[event.pointerId] = event.button
            target.setInteractionState(target.state.copy(pressed = true))
        }
        val capturedButton = captureButtons[event.pointerId]
        val releasedButton = event.action == PointerAction.UP && (capturedButton == null || capturedButton == event.button)
        if (event.action == PointerAction.CANCEL || releasedButton) {
            captureButtons.remove(event.pointerId)
            val previous = captures.remove(event.pointerId)
            if (previous != null && !previous.isDisposed) previous.setInteractionState(previous.state.copy(pressed = false))
        }
    }

    /**
     * Remove capture identity before delivery, then always attempt pressed-state cleanup.
     */
    fun cancel(predicate: (Element) -> Boolean = { true }) {
        val failures = UiInputFailures()
        captures.toMap().filterValues(predicate).forEach { (pointerId, node) ->
            captures.remove(pointerId)
            captureButtons.remove(pointerId)
            if (!node.isDisposed) {
                failures.capture { deliverCancel(pointerId, node) }
                failures.capture { if (!node.isDisposed) node.setInteractionState(node.state.copy(pressed = false)) }
            }
        }
        failures.rethrow()
    }

    private fun deliverCancel(pointerId: Int, target: Element) {
        val flags = RoutingFlags()
        val event = PointerEvent(PointerAction.CANCEL, pointer.point ?: Vec2.ZERO, pointerId = pointerId)
        val route = generateSequence(target) { it.parent }.toList().asReversed()
        route.forEach { if (!flags.stopped) deliver(it, EventPhase.CAPTURE, target, event, flags) }
        if (!flags.stopped) deliver(target, EventPhase.TARGET, target, event, flags)
        route.asReversed().forEach { if (!flags.stopped) deliver(it, EventPhase.BUBBLE, target, event, flags) }
        if (!target.isDisposed) target.behavior?.handle(target, RoutedEvent(event, target, target, EventPhase.TARGET, null, flags))
    }

    private fun deliver(node: Element, phase: EventPhase, target: Element, event: PointerEvent, flags: RoutingFlags) {
        if (!node.isDisposed) {
            val position = if (node.surface.isAttached) node.surface.fromRoot(event.position) else null
            node.dispatch(RoutedEvent(event, target, node, phase, position, flags))
        }
    }

    /**
     * Drop capture identities after UI teardown without another delivery.
     */
    fun clear() {
        captures.clear()
        captureButtons.clear()
    }
}
