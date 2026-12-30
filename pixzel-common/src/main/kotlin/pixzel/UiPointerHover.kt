package pixzel

import pixzel.component.ClipPolicy
import pixzel.component.Element
import pixzel.graphics.Rectangle
import pixzel.input.InputEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.PointerPolicy
import pixzel.input.WheelEvent
import pixzel.surface.Rect
import pixzel.surface.Vec2

/**
 * Owns raw host pointer position, hit traversal and hover state for actually placed geometry.
 */
internal class UiPointerHover(private val ui: SimpleUi) {

    private var hostPointer: Vec2? = null
    private val hovered = mutableSetOf<Element>()
    val point: Vec2? get() = hostPointer?.let { position -> ui.viewport.placedScale?.let { project(position, it) } }

    /**
     * Hit the topmost visible target within its geometry and clipping path.
     */
    fun hit(element: Element, position: Vec2, includeDisabled: Boolean = false): Element? {
        if (!ui.visibleAttached(element) || element.pointerPolicy == PointerPolicy.NONE) return null
        val enabled = includeDisabled || ui.effective(element)
        val local = element.surface.fromRoot(position) ?: return null
        val bounds = Rect(0f, 0f, element.surface.bounds.width, element.surface.bounds.height)
        if (!insideClip(element, local, bounds)) return null
        for (child in ui.sorted(element).asReversed()) {
            val matched = hit(child, position, includeDisabled)
            if (matched != null) return matched
        }
        return element.takeIf { enabled && it.pointerPolicy == PointerPolicy.AUTO && it.hitShape.contains(local, bounds.size) }
    }

    private fun insideClip(element: Element, local: Vec2, bounds: Rect): Boolean = when (element.clipPolicy) {
        ClipPolicy.BOUNDS -> Rectangle.contains(local, bounds)
        ClipPolicy.CONTENT -> Rectangle.contains(local, element.surface.contentBox)
        ClipPolicy.SHAPE -> element.clipShape.contains(local, bounds)
        else -> true
    }

    /**
     * Convert an actual host event against the placed viewport; wheel events leave the raw hover pointer unchanged.
     */
    fun prepare(original: InputEvent, prepared: Boolean): InputEvent? {
        val ready = prepared && ui.viewport.settle()
        if (original is PointerEvent) {
            hostPointer = if (original.action == PointerAction.LEAVE) null else original.position
            if (!ready || !settle()) return null
        }
        val scale = ui.viewport.placedScale

        return when (original) {
            is PointerEvent -> if (ready && scale != null) original.copy(position = project(original.position, scale)) else null
            is WheelEvent -> if (ready && scale != null) original.copy(position = project(original.position, scale)) else null
            else -> original
        }
    }

    /**
     * Reproject after a hover callback changes actual placement, without duplicating stable hover notifications.
     */
    fun settle(): Boolean {
        while (ui.viewport.settle()) {
            val version = ui.layoutVersion
            update()
            if (ui.lifecycle == UiLifecycle.CLOSED || ui.closing || !ui.viewport.settle()) return false
            if (ui.layoutVersion == version) return true
        }

        return false
    }

    /**
     * Apply only actual hover path transitions, retaining the original failure if any callback throws.
     */
    fun update() {
        val target = point?.let { hit(ui.root, it, includeDisabled = true) }
        val next = generateSequence(target) { it.parent }.toSet()
        val leaving = (hovered - next).filter { !it.isDisposed }
        val entering = (next - hovered).toList()
        hovered.clear()
        hovered.addAll(next)
        val failures = UiInputFailures()
        leaving.forEach { node -> failures.capture { node.setInteractionState(node.state.copy(hovered = false)) } }
        entering.forEach { node -> failures.capture { node.setInteractionState(node.state.copy(hovered = true)) } }
        failures.rethrow()
    }

    /**
     * Clear the last host position before focus-loss hover cleanup.
     */
    fun forgetPosition() {
        hostPointer = null
    }

    /**
     * Withdraw hovered descendants and include their callback failures in the enclosing detach cleanup.
     */
    fun detach(element: Element, failures: UiInputFailures) {
        val leaving = hovered.filter { node -> generateSequence(node) { it.parent }.any { it === element } }
        hovered.removeAll(leaving.toSet())
        leaving.filter { !it.isDisposed }.forEach { node ->
            failures.capture { node.setInteractionState(node.state.copy(hovered = false, pressed = false)) }
        }
    }

    private fun project(position: Vec2, scale: Float): Vec2 = Vec2(position.x / scale, position.y / scale)

    /**
     * Clear retained pointer and hover identities at UI teardown.
     */
    fun clear() {
        hostPointer = null
        hovered.clear()
    }
}
