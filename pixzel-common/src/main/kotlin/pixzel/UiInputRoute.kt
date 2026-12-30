package pixzel

import pixzel.component.Element
import pixzel.input.EventPhase
import pixzel.input.InputEvent
import pixzel.input.Key
import pixzel.input.KeyAction
import pixzel.input.KeyEvent
import pixzel.input.NavigationDirection
import pixzel.input.PointerEvent
import pixzel.input.RoutedEvent
import pixzel.input.RoutingFlags
import pixzel.input.WheelEvent
import kotlin.math.abs

/**
 * One actual ordered input route. Portals affect geometry but routing follows logical ancestry.
 */
internal class UiInputRoute(private val ui: SimpleUi, private val event: InputEvent, private val target: Element) {

    private val position = when (event) {
        is PointerEvent -> event.position
        is WheelEvent -> event.position
        else -> null
    }
    private val route = generateSequence(target) { it.parent }.toList().asReversed()
    val flags = RoutingFlags().apply { if (event is WheelEvent) scrollRemainder = event.delta }
    private val scrollEpsilon = .00001f

    /**
     * Deliver capture, target and bubble phases using one shared set of routing flags.
     */
    fun deliver() {
        route.forEach { if (!flags.stopped) dispatch(it, EventPhase.CAPTURE) }
        if (!flags.stopped) dispatch(target, EventPhase.TARGET)
        route.asReversed().forEach { if (!flags.stopped) dispatch(it, EventPhase.BUBBLE) }
    }

    private fun dispatch(node: Element, phase: EventPhase) {
        if (ui.effective(node)) node.dispatch(routed(node, phase))
    }

    private fun routed(node: Element, phase: EventPhase): RoutedEvent =
        RoutedEvent(event, target, node, phase, position?.let { node.surface.fromRoot(it) }, flags)

    /**
     * Run the selected behavior or propagate the exact remaining wheel delta along the logical route.
     */
    fun defaults() {
        if (event is WheelEvent) handleWheel(event)
        else if (!flags.prevented && ui.effective(target)) target.behavior?.handle(target, routed(target, EventPhase.TARGET))
    }

    private fun handleWheel(wheel: WheelEvent) {
        for (node in route.asReversed()) {
            val remainder = flags.scrollRemainder ?: wheel.delta
            val empty = abs(remainder.x) < scrollEpsilon && abs(remainder.y) < scrollEpsilon
            if (flags.prevented || flags.stopped || empty) break
            if (ui.effective(node)) node.behavior?.handle(node, routed(node, EventPhase.TARGET))
            if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return
        }
    }

    /**
     * Try directional focus only when the actual key-down route was neither consumed nor prevented.
     */
    fun navigate() {
        val key = event as? KeyEvent ?: return
        if (key.action != KeyAction.DOWN || flags.consumed || flags.prevented) return
        val direction = when (key.key) {
            Key.LEFT -> NavigationDirection.LEFT
            Key.RIGHT -> NavigationDirection.RIGHT
            Key.UP -> NavigationDirection.UP
            Key.DOWN -> NavigationDirection.DOWN
            else -> null
        }
        if (direction != null && ui.focus.move(direction)) flags.consumed = true
    }
}
