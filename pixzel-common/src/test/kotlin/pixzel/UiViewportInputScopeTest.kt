package pixzel

import org.junit.jupiter.api.Test
import pixzel.component.AbstractElement
import pixzel.component.ElementState
import pixzel.component.Painter
import pixzel.graphics.RecordingBackend
import pixzel.input.EventPhase
import pixzel.input.InputMode
import pixzel.input.Key
import pixzel.input.KeyAction
import pixzel.input.KeyEvent
import pixzel.input.PointerAction
import pixzel.input.PointerEvent
import pixzel.input.PointerPolicy
import pixzel.layout.LayoutPolicy
import pixzel.layout.unit.dp
import pixzel.platform.HostMetrics
import pixzel.platform.TestHost
import pixzel.platform.UiHost
import pixzel.surface.Placement
import pixzel.surface.Size
import pixzel.surface.Vec2
import pixzel.text.FixedFontTextService
import pixzel.text.TextLayout
import pixzel.text.TextRequest
import pixzel.text.TextService
import kotlin.time.Duration

/**
 * Actual owner callbacks cannot create independent viewport samples or mixed text geometry inside one observation.
 */
class UiViewportInputScopeTest {

    @Test
    fun directHostDeliveryLatchesNestedQueriesAndRetargetsHoverAfterScaleCallback() {
        val delegate = TestHost.of(400, 300)
        var armed = false
        var reads = 0
        val host = object : UiHost by delegate {
            override val metrics: HostMetrics
                get() {
                    val current = delegate.metrics
                    if (!armed || reads++ == 0) return current
                    return current.copy(
                        logicalSize = Size(80f, 60f), framebufferSize = Size(80f, 60f), generation = current.generation + 1
                    )
                }
        }
        val owner = ui(host, RecordingBackend.of(), FixedFontTextService.of())
        val second = owner.components.button("second").apply {
            layout.width = 40.dp
            layout.height = 30.dp
            placement = Placement(offset = Vec2(50f, 40f))
        }
        var switched = false
        val first = object : AbstractElement("first") {
            override fun setInteractionState(state: ElementState) {
                super.setInteractionState(state)
                if (state.hovered && !switched) {
                    switched = true
                    owner.settings = owner.settings.copy(uiScale = 2f)
                    check(owner.hitTest(Vec2(55f, 45f)) === second)
                }
            }
        }.apply {
            layout.width = 40.dp
            layout.height = 30.dp
            placement = Placement(offset = Vec2(100f, 80f))
            pointerPolicy = PointerPolicy.AUTO
        }
        var routed = 0
        second.onEvent(EventPhase.TARGET) {
            if ((it.event as? PointerEvent)?.action == PointerAction.DOWN) {
                check(owner.hitTest(Vec2(55f, 45f)) === second)
                routed++
            }
        }
        owner.root.add(first)
        owner.root.add(second)
        owner.frame(Duration.ZERO)
        delegate.queue(PointerEvent(PointerAction.DOWN, Vec2(110f, 90f)))
        armed = true

        host.drainEvents()
        check(reads == 1 && switched && routed == 1)
        check(!first.state.hovered && second.state.hovered)
        check(owner.root.surface.bounds.size == Size(200f, 150f))
        owner.hitTest(Vec2.ZERO)
        check(reads == 2 && owner.root.surface.bounds.size == Size(40f, 30f))
        owner.close()
    }

    @Test
    fun transientTextScaleChangeInsideMeasureCannotLeakIntoChildShapeCache() {
        val requests = mutableListOf<Float>()
        val delegate = FixedFontTextService.of()
        val text = object : TextService by delegate {
            override fun layout(request: TextRequest): TextLayout {
                requests += request.textScale
                return delegate.layout(request)
            }
        }
        val ui = ui(TestHost.of(), RecordingBackend.of(), text)
        val parent = ui.components.surface()
        val child = ui.components.text().apply { value = "Measured text" }
        parent.add(child)
        val base = parent.layoutPolicy
        var changed = false
        parent.layoutPolicy = LayoutPolicy { children, constraints, environment ->
            if (!changed) {
                changed = true
                ui.settings = ui.settings.copy(textScale = 2f)
                try {
                    base.measure(children, constraints, environment)
                } finally {
                    ui.settings = ui.settings.copy(textScale = 1f)
                }
            } else base.measure(children, constraints, environment)
        }
        ui.root.add(parent)

        ui.frame(Duration.ZERO)
        check(changed && requests.isNotEmpty() && requests.all { it == 1f })
        check(ui.statistics.layoutPasses >= 2)
        requests.clear()
        ui.settings = ui.settings.copy(textScale = 2f)
        ui.frame(Duration.ZERO)
        check(requests.isNotEmpty() && requests.all { it == 2f })
        ui.close()
    }

    @Test
    fun hostDeliveryFromLayoutOrPaintIsRejectedBeforeInputStateOrRouting() {
        val host = TestHost.of()
        val ui = ui(host, RecordingBackend.of(), FixedFontTextService.of())
        var routed = 0
        ui.root.onEvent(EventPhase.TARGET) { if (it.event is KeyEvent) routed++ }
        val base = ui.root.layoutPolicy
        var layoutAttempt = false
        ui.root.layoutPolicy = LayoutPolicy { children, constraints, environment ->
            if (!layoutAttempt) {
                layoutAttempt = true
                host.queue(KeyEvent(Key.A, KeyAction.DOWN))
                val failure = runCatching { host.drainEvents() }.exceptionOrNull()
                check(failure?.message == "Input delivery is not allowed during layout or paint")
            }
            base.measure(children, constraints, environment)
        }
        var paintAttempt = false
        ui.root.background = Painter { _, _ ->
            if (!paintAttempt) {
                paintAttempt = true
                host.queue(KeyEvent(Key.B, KeyAction.DOWN))
                val failure = runCatching { host.drainEvents() }.exceptionOrNull()
                check(failure?.message == "Input delivery is not allowed during layout or paint")
            }
        }

        ui.frame(Duration.ZERO)
        check(layoutAttempt && paintAttempt && routed == 0 && ui.inputMode == InputMode.POINTER)
        host.queue(KeyEvent(Key.C, KeyAction.DOWN))
        host.drainEvents()
        check(routed == 1 && ui.inputMode == InputMode.KEYBOARD)
        ui.close()
    }
}
