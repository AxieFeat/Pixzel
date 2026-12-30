package pixzel

import pixzel.component.Element
import pixzel.input.Composition
import pixzel.input.InputEvent
import pixzel.input.InputMode
import pixzel.input.Key
import pixzel.input.KeyAction
import pixzel.input.KeyEvent
import pixzel.input.NavigationCommand
import pixzel.input.NavigationDirection
import pixzel.input.PointerEvent
import pixzel.input.RoutingFlags
import pixzel.input.TextCommit
import pixzel.input.WheelEvent
import pixzel.input.WindowFocus
import pixzel.surface.Vec2

/**
 * Owns ordered input delivery and consumed-key identity; geometry, routing and pointer capture have separate owners.
 */
internal class UiInput(private val ui: SimpleUi) {

    val pointer = UiPointerHover(ui)
    val captures = UiPointerCaptures(ui, pointer)
    private var dispatching = false
    var inputMode = InputMode.POINTER
        private set
    private val consumedKeys = mutableSetOf<Pair<Key, Int>>()

    /**
     * Direct UI-coordinate hit test after current geometry is placed.
     */
    fun hitTest(point: Vec2): Element? {
        ui.assertThread()
        if (!ui.viewport.query()) return null

        return pointer.hit(ui.root, point)
    }

    /**
     * Execute the public navigation command using current laid-out geometry.
     */
    fun navigate(command: NavigationCommand): Boolean {
        ui.assertMutable()
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return false
        inputMode = InputMode.NAVIGATION
        if (!ui.viewport.query()) return false

        return when (command) {
            NavigationCommand.NEXT -> ui.focus.move(true)
            NavigationCommand.PREVIOUS -> ui.focus.move(false)
            NavigationCommand.LEFT -> ui.focus.move(NavigationDirection.LEFT)
            NavigationCommand.RIGHT -> ui.focus.move(NavigationDirection.RIGHT)
            NavigationCommand.UP -> ui.focus.move(NavigationDirection.UP)
            NavigationCommand.DOWN -> ui.focus.move(NavigationDirection.DOWN)
            NavigationCommand.ACTIVATE -> {
                val target = ui.focus.focused?.takeIf(ui::effective)
                val action = target?.semantics?.actions?.get("activate")
                if (action != null) {
                    action()
                    true
                } else false
            }

            NavigationCommand.CANCEL -> ui.overlays.dismissTop()
        }
    }

    /**
     * Admit exactly one ordered event, retaining its observation until every actual callback returns.
     */
    fun dispatch(original: InputEvent): Boolean {
        ui.assertThread()
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return false
        check(!dispatching) { "Recursive Ui input delivery" }
        ui.viewport.beginInput()
        dispatching = true
        try {
            when (original) {
                is PointerEvent, is WheelEvent -> {
                    inputMode = InputMode.POINTER
                }
                is KeyEvent, is TextCommit, is Composition -> {
                    inputMode = InputMode.KEYBOARD
                }
            }
            return dispatchObserved(original, ui.viewport.prepareInput())
        } finally {
            ui.viewport.finishInput()
            dispatching = false
        }
    }

    private fun dispatchObserved(original: InputEvent, prepared: Boolean): Boolean {
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return false
        val focusLost = original is WindowFocus && !original.focused
        // Focus loss already cancels every capture inside its mandatory cleanup block below.
        val suspendCaptures = !ui.viewport.drawable && !focusLost
        captures.cancel { suspendCaptures || !ui.effective(it) }
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return false
        val event = pointer.prepare(original, prepared) ?: return false
        if (event is WindowFocus && !event.focused) {
            consumedKeys.clear()
            val failures = UiInputFailures()
            failures.capture {
                pointer.forgetPosition()
                pointer.update()
            }
            failures.capture { captures.cancel() }
            failures.capture { ui.focus.clear() }
            failures.rethrow()
            return false
        }
        if (event is KeyEvent && event.key == Key.TAB) {
            if (event.action == KeyAction.DOWN) ui.focus.move(!event.modifiers.shift)
            return true
        }

        return route(event)
    }

    private fun route(event: InputEvent): Boolean {
        val target = when (event) {
            is PointerEvent -> captures.target(event.pointerId) ?: pointer.hit(ui.root, event.position)
            is WheelEvent -> pointer.hit(ui.root, event.position)
            else -> ui.focus.focused?.takeIf(ui::effective)
        } ?: ui.root
        val route = UiInputRoute(ui, event, target)
        val identity = (event as? KeyEvent)?.let { it.key to it.physicalCode }
        applyKeyRelease(event, identity, route.flags)
        route.deliver()
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return route.flags.consumed
        route.defaults()
        if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing) return route.flags.consumed
        route.navigate()
        recordOutcome(event, identity, route.flags)

        return route.flags.consumed
    }

    private fun applyKeyRelease(event: InputEvent, identity: Pair<Key, Int>?, flags: RoutingFlags) {
        if (event is KeyEvent && event.action == KeyAction.UP && consumedKeys.remove(checkNotNull(identity))) flags.consumed = true
    }

    private fun recordOutcome(event: InputEvent, identity: Pair<Key, Int>?, flags: RoutingFlags) {
        if (event is PointerEvent) captures.record(event, flags)
        if (event is KeyEvent && event.action != KeyAction.UP && flags.consumed) consumedKeys += checkNotNull(identity)
    }

    /**
     * Withdraw captures, focus and hover for a detached subtree even when earlier cleanup fails.
     */
    fun detached(element: Element) {
        ui.assertMutable()
        val failures = UiInputFailures()
        failures.capture { captures.cancel { node -> generateSequence(node) { it.parent }.any { it === element } } }
        failures.capture { ui.focus.detached(element) }
        pointer.detach(element, failures)
        failures.rethrow()
    }

    /**
     * Clear all ordered-input state after UI teardown.
     */
    fun clearState() {
        pointer.clear()
        captures.clear()
        consumedKeys.clear()
    }
}
